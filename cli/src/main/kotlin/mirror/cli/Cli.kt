package mirror.cli

import kotlin.io.path.Path
import kotlin.io.path.isRegularFile
import kotlin.system.exitProcess

private data class Option(val name: String, val help: String = "", val type: String = "", val default: String = "")
private data class Command(val name: String, val help: String, val options: List<Option> = emptyList(), val named: Boolean = false)
private val only = Option("only", "regex over preview ids", "string")
private val scheme = Option("scheme", "Gradle application module to build or serve, such as :mobile", "string")
private val commands = listOf(
    Command("fetch", "clone the app's pinned source"),
    Command("schemes", "list an app's Android application schemes"),
    Command("render", "render every @Preview on the JVM", listOf(
        only, Option("shards", type = "int", default = "4"),
        Option("keep", "keep previous output (for --only reruns)"),
        Option("text", "also record every text layout for `mirror text`"),
        Option("output", "write this render to a staging directory", "string"),
    )),
    Command("index", "rebuild index.json and tokens.json from trees/"),
    Command("update", "rebuild affected previews and atomically publish the board", listOf(
        Option("check", "compare preview IDs, live IDs, shots and trees with a clean rebuild"),
        Option("release", "build an optimized live distribution"),
        Option("watch", "keep monitoring input contents and reuse warm render workers"),
        Option("prepare", "build and optionally check the JVM and live outputs before publication"),
    )),
    Command("board", "build the board site; --serve to run it with comments and cursors",
        listOf(Option("serve"), Option("addr", type = "string", default = "127.0.0.1:8737"),
            Option("development", "use the development live build"),
            Option("ref", "build a Git commit, branch or pull request in a separate worktree", "string"),
            Option("origin", "trusted HTTP or HTTPS origin for serving and sharing", "string"))),
    Command("live", "compile the app's previews to Kotlin/Wasm (pruning what cannot port)", listOf(
        Option("fresh", "forget earlier pruning decisions"), Option("release", "optimized (smaller, slower to build) wasm"),
        Option("why", "show JVM preview coverage and pruning causes for the current build"),
        Option("reference", "generate the preview registry from a staged JVM render", "string"),
    )),
    Command("verify", "screenshot live previews in headless Chrome and pixel-compare with the JVM render", listOf(
        only, Option("settle", "seconds to wait after the first frames", "float", "1.0"),
        Option("timeout", "seconds to wait for the preview to render", "float", "30.0"),
        Option("workers", "parallel Chrome workers for standalone captures", "int", Verify.DEFAULT_WORKERS.toString()),
        Option("fresh-page", "load a new page for each standalone capture"),
        Option("no-images", "write only the verification reports"),
        Option("board", "compare the current published board's saved frames with the JVM"),
        Option("fresh-board", "build or refresh the board and compare fresh Skia replay with the JVM"),
        Option("threshold", "published board difference threshold as a percentage", "float", "0.5"),
        Option("development", "use the development build when verification needs to build a board"),
        Option("query", "extra live page parameters, e.g. hinting=none&subpixel=0", "string"),
        Option("reference", "compare against a staged JVM render", "string"),
        Option("repeat-reference", "check an independent JVM render of the same inputs for pixel drift", "string"),
    )),
    Command("serve", "keep a render service loaded and re-render previews as the code changes",
        listOf(Option("port", type = "int", default = "8738"))),
    Command("text", "replay the JVM's recorded text layouts in the live build and compare (needs render --text)", listOf(
        only.copy(help = "regex over sample ids"), Option("baseline", "compare with a saved report", "string"),
        Option("save", "save this report as a named baseline", "string"),
        Option("level", "compose (default), layout (StaticLayout lines) or glyphs (shaping)", "string", "compose"),
        Option("query", "extra live page parameters, e.g. text=skia for the Skia text backend", "string"),
    )),
    Command("snapshot", "save the current render as a named baseline", named = true),
    Command("diff", "compare the current render with a saved baseline", named = true),
    Command("upstream", "inventory translation pins and compare upstream releases"),
).map { cmd -> if (cmd.name in setOf("fetch", "schemes", "upstream")) cmd else cmd.copy(options = cmd.options + scheme) }
private val commandNames = commands.joinToString(",", "{", "}") { it.name }

fun main(args: Array<String>) {
    try {
        dispatch(args.toList())
    } catch (failure: CliFailure) {
        failure.message?.let { System.err.println(it) }
        exitProcess(failure.status)
    }
}

private fun dispatch(args: List<String>) {
    if (args.firstOrNull() in listOf("-h", "--help")) return printHelp(null)
    val name = args.firstOrNull() ?: usageError(null, "the following arguments are required: cmd")
    if (name == "upstream") return Upstream.run(args.drop(1))
    if (name.startsWith("-") && args.drop(1).isEmpty()) usageError(null, "the following arguments are required: cmd")
    val command = commands.find { it.name == name } ?: usageError(null, "argument cmd: invalid choice: ${repr(name)} (choose from ${commands.joinToString(", ") { repr(it.name) }})")
    val options = command.options.associate { it.name to it.default }.toMutableMap()
    val pos = mutableListOf<String>()
    val extra = mutableListOf<String>()
    var literal = false
    var i = 1
    while (i < args.size) {
        val arg = args[i++]
        when {
            !literal && arg == "--" -> literal = true
            !literal && arg in listOf("-h", "--help") -> return printHelp(command)
            !literal && looksLikeOption(arg) -> {
                val key = arg.substringBefore('=').removePrefix("--")
                val matches = command.options.filter { arg.startsWith("--") && it.name.startsWith(key) }
                val option = matches.find { it.name == key } ?: matches.singleOrNull()
                if (option == null) {
                    if (matches.size > 1) usageError(command, "ambiguous option: $arg could match ${matches.joinToString(", ") { "--${it.name}" }}")
                    extra += arg
                    continue
                }
                val flag = "--${option.name}"
                if (option.type.isEmpty()) {
                    if ('=' in arg) usageError(command, "argument $flag: ignored explicit argument ${repr(arg.substringAfter('='))}")
                    options[option.name] = "1"
                } else {
                    val value = if ('=' in arg) arg.substringAfter('=') else {
                        if (i == args.size || looksLikeOption(args[i])) usageError(command, "argument $flag: expected one argument")
                        args[i++]
                    }
                    if ((option.type == "int" && value.toIntOrNull() == null) ||
                        (option.type == "float" && value.toDoubleOrNull() == null)) {
                        usageError(command, "argument $flag: invalid ${option.type} value: ${repr(value)}")
                    }
                    options[option.name] = value
                }
            }
            pos.size < if (command.named) 2 else 1 -> pos += arg
            else -> extra += arg
        }
    }
    val required = if (command.named) listOf("app", "name") else listOf("app")
    if (pos.size < required.size) usageError(command, "the following arguments are required: ${required.drop(pos.size).joinToString(", ")}")
    if (extra.isNotEmpty()) usageError(null, "unrecognized arguments: ${extra.joinToString(" ")}")
    val project = load(pos[0])
    fun opt(key: String) = options.getValue(key)
    fun optional(key: String) = options[key].orEmpty()
    fun path(key: String) = opt(key).takeIf { it.isNotBlank() }?.let { Path(it).toAbsolutePath().normalize() }
    if (name == "fetch") return Fetch.run(project)
    val discovered = Schemes.discover(project, reuse = name in setOf("index", "verify", "text", "snapshot", "diff") ||
        optional("why").isNotEmpty() && optional("fresh").isEmpty() && optional("release").isEmpty())
    if (name == "schemes") {
        println(json(discovered.mapNotNull { it.scheme?.fields(project.name) }, indent = 2))
        return
    }
    val requested = opt("scheme")
    val selected = if (requested.isNotEmpty()) listOf(discovered.find { it.scheme?.module == requested }
        ?: fail("Unknown scheme $requested. Available modules: ${discovered.mapNotNull { it.scheme?.module }.joinToString()}"))
    else if (name in setOf("serve", "snapshot", "diff") || optional("watch").isNotEmpty() ||
        listOf("output", "reference", "repeat-reference").any { optional(it).isNotEmpty() }) discovered.take(1)
    else discovered
    if (name == "board") {
        val development = opt("development").isNotEmpty()
        val boards = selected.map { app ->
            if (opt("ref").isEmpty()) {
                Board.build(app, development = development, buildProduction = true)
                app
            } else BoardVersion.build(app, opt("ref"), development)
        }
        if (opt("serve").isNotEmpty()) Board.serve(boards.first(), opt("addr"), opt("origin"))
        return
    }
    for (app in selected) {
        if (selected.size > 1) println("${app.title} · ${app.scheme?.label}")
        when (name) {
            "render" -> {
                Render.run(app.copy(renderOutput = path("output")), opt("only"), opt("shards").toInt(),
                    keep = opt("keep").isNotEmpty() || opt("only").isNotEmpty(), text = opt("text").isNotEmpty())
            }
            "index" -> println(display(Render.index(app)))
            "update" -> {
                val check = opt("check").isNotEmpty()
                val release = opt("release").isNotEmpty()
                val prepare = opt("prepare").isNotEmpty()
                if (opt("watch").isNotEmpty()) Update.watch(app, check, release, prepare)
                else Update.run(app, check, release, prepare = prepare)
            }
            "live" -> {
                val fresh = opt("fresh").isNotEmpty()
                val release = opt("release").isNotEmpty()
                val why = opt("why").isNotEmpty()
                val input = app.copy(renderOutput = path("reference"))
                if (input.renderOutput != null && !(input.renderDir / "index.json").isRegularFile()) {
                    fail("No render index in ${input.renderDir}")
                }
                if (!why || fresh || release) Live.build(input, fresh, release)
                if (why) LiveCoverage.print(input)
            }
            "verify" -> {
                val workers = opt("workers").toInt()
                if (workers < 1) usageError(command, "argument --workers: expected a positive integer")
                val input = app.copy(renderOutput = path("reference"))
                if (opt("board").isNotEmpty()) {
                    val threshold = opt("threshold").toDouble()
                    if (threshold !in 0.0..100.0) usageError(command, "argument --threshold: expected a percentage from 0 to 100")
                    VerifyPublishedBoard.run(input, opt("only"), opt("timeout").toDouble(), threshold / 100,
                        saveImages = opt("no-images").isEmpty(), development = opt("development").isNotEmpty())
                    continue
                }
                Verify.run(
                    input, opt("only"),
                    settle = opt("settle").toDouble(), timeout = opt("timeout").toDouble(), query = opt("query"),
                    saveImages = opt("no-images").isEmpty(), board = opt("fresh-board").isNotEmpty(),
                    repeatReference = path("repeat-reference"), development = opt("development").isNotEmpty(),
                    workers = workers, freshPage = opt("fresh-page").isNotEmpty(),
                )
            }
            "serve" -> Serve.run(app, opt("port").toInt())
            "text" -> Textcheck.run(app, opt("only"), opt("baseline"), opt("save"), opt("level"), opt("query"))
            "snapshot" -> Diff.snapshot(app, pos[1])
            "diff" -> Diff.run(app, pos[1])
        }
    }
}

private fun looksLikeOption(arg: String) =
    arg.startsWith('-') && arg != "-" && !Regex("-[0-9]*\\.?[0-9]+").matches(arg)

private fun usage(command: Command?): String {
    if (command == null) return "usage: mirror [-h]\n              $commandNames ..."
    val prefix = "usage: mirror ${command.name} "
    val continuation = " ".repeat(prefix.length)
    val options = listOf("[-h]") + command.options.map {
        if (it.type.isEmpty()) "[--${it.name}]" else "[--${it.name} ${it.name.uppercase()}]"
    }
    val positional = if (command.named) "app name" else "app"
    val oneLine = prefix + options.joinToString(" ") + " " + positional
    return if (oneLine.length <= 78) oneLine else wrap(options, prefix, continuation) + "\n" + continuation + positional
}

private fun usageError(command: Command?, message: String): Nothing {
    System.err.println(usage(command))
    val program = if (command == null) "mirror" else "mirror ${command.name}"
    throw CliFailure("$program: error: $message", 2)
}

private fun printHelp(command: Command?) {
    if (command == null) println("Mirror — Jetpack Compose previews in the browser")
    println(usage(command))
    println("\npositional arguments:")
    val help = "show this help message and exit"
    if (command == null) {
        println("  $commandNames")
        commands.forEach { printHelpRow(it.name, it.help, 24, 4) }
        println("\noptions:")
        printHelpRow("-h, --help", help, 24)
        return
    }
    println("  app")
    if (command.named) println("  name")
    println("\noptions:")
    val options = command.options.map {
        (if (it.type.isEmpty()) "--${it.name}" else "--${it.name} ${it.name.uppercase()}") to it.help
    }
    val width = maxOf(10, options.maxOfOrNull { it.first.length } ?: 0) + 4
    printHelpRow("-h, --help", help, width)
    options.forEach { (label, text) -> printHelpRow(label, text, width) }
}

private fun printHelpRow(label: String, help: String, width: Int, left: Int = 2) {
    val header = " ".repeat(left) + label
    if (help.isEmpty()) println(header)
    else println(wrap(help.split(' '), header.padEnd(width), " ".repeat(width)))
}

private fun wrap(words: List<String>, prefix: String, continuation: String): String = buildString {
    var column = prefix.length
    append(prefix)
    for ((index, word) in words.withIndex()) {
        val space = if (index == 0) 0 else 1
        if (column + space + word.length > 78 && column > continuation.length) {
            // argparse's help wraps long hyphenated words such as pixel-compare.
            val hyphen = word.indexOf('-')
            if (hyphen > 0 && column + space + hyphen + 1 <= 78 && !word.startsWith("--") && !word.startsWith("[")) {
                append(' ').append(word.substring(0, hyphen + 1)).append('\n').append(continuation)
                append(word.substring(hyphen + 1))
                column = continuation.length + word.length - hyphen - 1
            } else {
                append('\n').append(continuation).append(word)
                column = continuation.length + word.length
            }
        } else {
            if (space != 0) append(' ')
            append(word)
            column += space + word.length
        }
    }
}
