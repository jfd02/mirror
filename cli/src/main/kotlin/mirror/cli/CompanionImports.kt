package mirror.cli

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

internal class CompanionImports private constructor(private val qualifiedMembers: Map<String, String>) {
    fun rewrite(line: String): String {
        val path = importPath.find(line)?.groups?.get(1) ?: return line
        val replacement = qualifiedMembers[path.value.replace("`", "")] ?: return line
        return line.replaceRange(path.range, replacement)
    }

    companion object {
        private val importPath = Regex("""^\s*import\s+((?:[\w]+|`[^`]+`)(?:\.(?:[\w]+|`[^`]+`))*)(?![\w`])""")

        fun fromDirectories(vararg roots: Path): CompanionImports = fromSources(roots.asSequence()
            .flatMap { it.walk().asSequence() }.filter { it.extension == "kt" && it.isRegularFile() }.map { it.readText() })

        internal fun fromSources(sources: Sequence<String>): CompanionImports = CompanionImports(buildMap {
            for (text in sources) {
                if (!Regex("""\bcompanion\s+object\b""").containsMatchIn(KotlinScan.codeMask(text))) continue
                val file = KotlinMembers.parse(text)
                val pkg = file.packageDirective?.packageNameExpression?.text.orEmpty()

                fun visit(owner: KtClassOrObject, parent: String) {
                    val ownerName = owner.nameIdentifier?.text ?: return
                    val path = if (parent.isEmpty()) ownerName else "$parent.$ownerName"
                    val nested = owner.declarations.filterIsInstance<KtClassOrObject>()
                    val companion = nested.filterIsInstance<KtObjectDeclaration>().firstOrNull { it.isCompanion() }
                    if (companion != null) {
                        val hidden = companion.hasModifier(KtTokens.PRIVATE_KEYWORD) || companion.hasModifier(KtTokens.PROTECTED_KEYWORD)
                        val nestedNames = nested.mapNotNull { it.name }.toSet()
                        val companionName = companion.nameIdentifier?.text ?: "Companion"
                        if (!hidden) for (member in companion.declarations) {
                            val name = when (member) {
                                is KtNamedFunction -> member.nameIdentifier?.text?.takeIf { member.receiverTypeReference == null }
                                is KtProperty -> member.nameIdentifier?.text?.takeIf { member.receiverTypeReference == null }
                                else -> null
                            } ?: continue
                            if (member.hasModifier(KtTokens.PRIVATE_KEYWORD) || member.hasModifier(KtTokens.PROTECTED_KEYWORD) ||
                                name.trim('`') in nestedNames) continue
                            put("$path.$name".replace("`", ""), "$path.$companionName.$name")
                        }
                        // A companion can itself declare classes addressable by their existing path.
                        companion.declarations.filterIsInstance<KtClassOrObject>().forEach { visit(it, "$path.$companionName") }
                    }
                    nested.filter { it != companion }.forEach { visit(it, path) }
                }

                file.declarations.filterIsInstance<KtClassOrObject>().forEach { visit(it, pkg) }
            }
        })
    }
}
