package mirror.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.*

internal data class Scheme(val module: String, val label: String, val id: String, val primary: Boolean) {
    fun path(app: String, ref: String = "") = "/$app/" +
        (if (ref.isEmpty()) "" else "@${URLEncoder.encode(ref, UTF_8).replace("+", "%20")}/") +
        (if (primary) "" else "~$id/")

    fun fields(app: String, ref: String = "") = mapOf("module" to module, "label" to label, "path" to path(app, ref))
}

internal object Schemes {
    fun discover(app: App, reuse: Boolean = false): List<App> {
        if (!(app.root / "gradlew").isRegularFile()) {
            if (!app.discoverModules && app.modules.size == 1) return listOf(app)
            fail("Run mirror fetch ${app.name} first")
        }
        val workspace = (OUT / app.name).createDirectories()
        val variants = app.variants.mapValues { it.value.str } + app.render.obj("variants").mapValues { it.value.str }
        val request = json(mapOf("modules" to if (app.discoverModules) emptyList() else app.modules,
            "variants" to variants, "defaultVariant" to app.renderVariant))
        val cache = workspace / "scheme-model.json"
        val key = json(listOf(app.root.toString(), request))
        val saved = cache.takeIf { it.isRegularFile() }?.readJson()?.obj?.takeIf { it.str("key") == key }
        if (reuse && saved != null) return select(app, saved.obj("model"), saved.str("primary"))
        Render.ensureLocalProperties(app)
        val temp = createTempFile(workspace, ".schemes-", ".json")
        val log = createTempFile(workspace, ".schemes-", ".log")
        var success = false
        try {
            val command = Render.gradleCommand(app) + LocalMaven.gradleArgs(app) + Render.manifestFixtureArgs(app) + listOf(
                "--no-configuration-cache", "--no-configure-on-demand", "--no-parallel", "--no-scan",
                "-Dorg.gradle.unsafe.isolated-projects=false", "--init-script", (REPO / "render/schemes.gradle").toString(),
                "-Dcanvas.schemes.output=$temp", "-Dcanvas.schemes.request=$request", ":canvasSchemes",
            )
            val child = process(command, env = gradleEnv()).logged(log)
            if (withChild(child) { child.waitFor() } != 0) gradleFailure(log)
            val model = temp.readJson().obj
            val applications = model.obj("applications").mapValues { (_, value) ->
                JsonObject(value.obj + ("label" to JsonPrimitive(deviceLabel(Path(value.obj.str("manifest"))))))
            }
            val labeled = JsonObject(model + ("applications" to JsonObject(applications)))
            val targets = select(app, labeled, saved?.str("primary").orEmpty())
            Board.publish(cache, mapOf("key" to key, "model" to labeled, "primary" to targets.first().scheme?.module))
            success = true
            return targets
        } finally {
            temp.deleteIfExists()
            if (success) log.deleteIfExists()
        }
    }

    fun select(app: App, model: JsonObject, previousPrimary: String = ""): List<App> {
        val modules = model.obj("modules")
        val roots = if (app.discoverModules) modules.keys.sorted()
            else app.modules.distinct().filterNot { modules.obj(it).bool("test") }
        val applications = roots.filter { modules.obj(it).bool("application") }
        if (applications.isEmpty()) {
            if (app.discoverModules) fail("No Android application modules in ${app.name}")
            if (roots.isEmpty()) fail("No preview modules in ${app.name}")
            return listOf(app.copy(modules = roots))
        }
        val selected = model.obj("applications")
        for (module in applications) {
            if (module !in selected) fail("Android application $module has no ${app.renderVariant(module)} variant")
        }
        val labels = applications.associateWith { module ->
            val variant = selected.obj(module)
            variant.str("label").ifEmpty { deviceLabel(Path(variant.str("manifest"))) }
        }
        val counts = labels.values.groupingBy { it }.eachCount()
        val ordered = if (app.discoverModules) applications.sortedWith(
            compareBy<String> { it != previousPrimary }.thenBy { labels[it] != "Phone" }.thenBy { it },
        ) else applications
        val schemes = ordered.mapIndexed { index, module ->
            val label = labels.getValue(module)
            val raw = module.removePrefix(":")
            val slug = raw.replace(Regex("[^A-Za-z0-9_-]"), "-").ifEmpty { "root" }
            val id = if (raw == slug && slug.length <= 96) slug else slug.take(96) + "-" + digest(module).take(16)
            Scheme(module, if (counts.getValue(label) == 1) label else module.trim(':').ifEmpty { "root" }, id, index == 0)
        }
        val explicitLibraries = roots.filter { it !in applications }
        return schemes.map { scheme ->
            val libraries = selected.obj(scheme.module).obj("libraries")
            val preserveScope = !app.discoverModules && explicitLibraries.isNotEmpty()
            val previews = when {
                preserveScope && schemes.size == 1 -> roots
                preserveScope -> roots.filter { it == scheme.module || it in libraries }
                else -> listOf(scheme.module) + libraries.keys.filter { modules.obj(it).bool("previewLibrary") }.sorted()
            }
            val directories = previews.mapNotNull { module ->
                val directory = modules.obj(module).str("directory").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                module to Path(directory).relativeTo(app.root).toString().ifEmpty { "." }
            }.toMap()
            val selectedVariants = libraries.mapValues { (_, value) ->
                // Android's variant names start lower case; Gradle test task suffixes start upper case.
                JsonPrimitive(value.str.replaceFirstChar { it.uppercaseChar() })
            }.filterValues { it.str.isNotEmpty() }
            val variant = selected.obj(scheme.module).str("variant").replaceFirstChar { it.uppercaseChar() }
            val variants = selectedVariants.toMutableMap()
            if (variant.isNotEmpty()) variants[scheme.module] = JsonPrimitive(variant)
            app.copy(modules = previews, moduleDirectories = directories + app.moduleDirectories,
                variants = JsonObject(variants + app.variants), scheme = scheme, schemes = schemes)
        }
    }

    private fun deviceLabel(manifest: Path): String {
        val factory = DocumentBuilderFactory.newDefaultInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }
        val elements = factory.newDocumentBuilder().parse(manifest.toFile()).getElementsByTagName("uses-feature")
        val features = (0 until elements.length).map { index ->
            (elements.item(index) as org.w3c.dom.Element).getAttributeNS("http://schemas.android.com/apk/res/android", "name")
        }.toSet()
        return when {
            "android.hardware.type.watch" in features -> "Watch"
            "android.software.leanback" in features -> "TV"
            "android.hardware.type.automotive" in features -> "Car"
            else -> "Phone"
        }
    }
}
