package mirror.cli

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassInitializer
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtSecondaryConstructor

/** Recover bodies with a known type. Kotlin still checks the unchanged declaration on the next compile. */
internal object BodyStubs {
    data class Placeholder(val modifier: String?)
    data class Body(val key: String, val start: Int, val end: Int, val block: Boolean, val placeholder: Placeholder?)

    private val unresolved = Regex("""Unresolved (?:reference '([^']+)'|qualified name: ([\w.]+))""")
    private val unresolvedReceiver = Regex("""on receiver of type '([\w.]+)'""")

    private fun subject(diagnostic: String): String {
        val name = unresolved.find(diagnostic)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
            ?: return diagnostic.substringAfter(' ').substringBefore('\n').trimEnd('.')
        val receiver = unresolvedReceiver.find(diagnostic)?.groupValues?.get(1)?.substringAfterLast('.')
        return if (receiver == null) name else "$receiver.$name"
    }

    class Scan(private val source: String, val bodies: List<Body>) {
        private val lines = buildList {
            add(0)
            for (i in source.indices) if (source[i] == '\n') add(i + 1)
        }

        fun at(line: Int, column: Int): Body? {
            val start = lines.getOrNull(line - 1) ?: return null
            val end = lines.getOrNull(line) ?: source.length
            val offset = start + column - 1
            if (offset !in start until end) return null
            return bodies.firstOrNull { offset in it.start until it.end }
        }

        fun rewrite(decisions: Map<String, String>, applied: MutableMap<String, String>,
                    placeholders: MutableSet<String> = mutableSetOf(), throwing: Set<String> = emptySet()): String {
            val result = StringBuilder(source)
            for (body in bodies.asReversed()) {
                val diagnostic = decisions[body.key] ?: continue
                fun quote(s: String) = json(s, ascii = false).replace("$", "\\$")
                val literal = quote(diagnostic)
                val placeholder = body.placeholder.takeUnless { body.key in throwing }
                val call = if (placeholder == null) "mirror.live.unported($literal)" else {
                    placeholders.add(body.key)
                    val modifier = placeholder.modifier?.let { ", `$it`" }.orEmpty()
                    "mirror.live.unportedComposable(${quote(subject(diagnostic))}, $literal$modifier)"
                }
                val padding = source.substring(body.start, body.end).filter { it == '\n' || it == '\r' }
                val replacement = if (body.block) "{ $call$padding }" else "$call$padding"
                result.replace(body.start, body.end, replacement)
                applied[body.key] = diagnostic
            }
            return result.toString()
        }
    }

    fun scan(source: String, isPreview: (Int) -> Boolean = { false }, ownerKey: (Int) -> String?): Scan {
        val file = KotlinMembers.parse(source.replace('\r', ' '))
        val imports = file.importDirectives.filterNot { it.isAllUnder }.mapNotNull { item ->
            item.importedFqName?.let { (item.aliasName ?: it.shortName().asString()) to it.asString() }
        }.toMap()
        val stars = file.importDirectives.filter { it.isAllUnder }.map { it.importedFqName?.asString() }.toSet()
        fun matches(spelling: String?, fqName: String): Boolean = spelling != null &&
            (spelling == fqName || (imports[spelling]?.let { it == fqName }
                ?: (spelling == fqName.substringAfterLast('.') && fqName.substringBeforeLast('.') in stars)))
        val newlines = source.indices.filter { source[it] == '\n' }.toIntArray()
        fun line(offset: Int): Int {
            val index = newlines.binarySearch(offset)
            return if (index < 0) -index else index + 1
        }
        val bodies = buildList {
            fun addBody(key: String, expression: KtExpression?, block: Boolean = expression is KtBlockExpression,
                        placeholder: Placeholder? = null) {
                if (expression != null && !expression.textRange.isEmpty) {
                    add(Body(key, expression.textRange.startOffset, expression.textRange.endOffset, block, placeholder))
                }
            }

            fun visit(declaration: KtDeclaration, owner: KtClassOrObject?, path: String) {
                // Objects, companions and enum entries can run initializers when their values are referenced.
                val instance = owner is KtClass && owner !is KtEnumEntry && !owner.isEnum() && !owner.isAnnotation()
                val at = line(declaration.textOffset)
                when (declaration) {
                    is KtClassOrObject -> {
                        for (member in declaration.declarations) {
                            val name = (member as? KtClassOrObject)?.let(KotlinMembers::label)
                            val scope = if (name != null) "$path${KotlinMembers.separator}$name" else path
                            visit(member, declaration, scope)
                        }
                    }
                    is KtNamedFunction -> {
                        if (declaration.hasBlockBody() || declaration.typeReference != null) {
                            val returnType = declaration.typeReference?.text
                            val unit = returnType == null || returnType == "kotlin.Unit" ||
                                (returnType == "Unit" && imports["Unit"] == null) || imports[returnType] == "kotlin.Unit"
                            val composable = unit && declaration.annotationEntries.any {
                                matches(it.typeReference?.text, "androidx.compose.runtime.Composable")
                            }
                            if (!composable && owner == null && isPreview(at)) return
                            val modifier = declaration.valueParameters.firstOrNull {
                                it.name == "modifier" && !it.isVarArg && matches(it.typeReference?.text, "androidx.compose.ui.Modifier")
                            }?.name
                            val receiver = declaration.receiverTypeReference?.text?.plus(".").orEmpty()
                            val params = declaration.valueParameters.joinToString(", ") { it.typeReference?.text.orEmpty() }
                            addBody("$path${KotlinMembers.separator}fun $receiver${declaration.name}($params)@$at",
                                declaration.bodyExpression, placeholder = if (composable) Placeholder(modifier) else null)
                        }
                    }
                    is KtProperty -> {
                        val receiver = declaration.receiverTypeReference?.text?.plus(".").orEmpty()
                        val key = "$path${KotlinMembers.separator}$receiver${declaration.name}@$at"
                        val knownType = declaration.typeReference != null || declaration.getter?.typeReference != null ||
                            declaration.initializer != null
                        if (knownType) addBody("$key getter", declaration.getter?.bodyExpression)
                        addBody("$key setter", declaration.setter?.bodyExpression)
                        if (instance && declaration.typeReference != null && !declaration.hasModifier(KtTokens.CONST_KEYWORD)) {
                            addBody("$key initializer", declaration.initializer, block = false)
                        }
                    }
                    is KtSecondaryConstructor -> if (instance) {
                        val params = declaration.valueParameters.joinToString(", ") { it.typeReference?.text.orEmpty() }
                        addBody("$path${KotlinMembers.separator}constructor($params)@$at", declaration.bodyExpression)
                    }
                    is KtClassInitializer -> if (instance) {
                        val body = declaration.body
                        val peers = owner.declarations.filterIsInstance<KtClassInitializer>()
                        val index = peers.takeWhile { it !== declaration }.count { line(it.textOffset) == at }
                        addBody("$path${KotlinMembers.separator}init@$at#$index", body)
                    }
                }
            }

            for (declaration in file.declarations) {
                val key = ownerKey(line(declaration.textOffset)) ?: continue
                visit(declaration, null, key)
            }
        }
        return Scan(source, bodies.sortedBy { it.start })
    }
}
