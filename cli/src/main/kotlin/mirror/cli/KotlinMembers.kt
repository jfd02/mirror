package mirror.cli

import org.jetbrains.kotlin.cli.jvm.compiler.setupIdeaStandaloneExecution
import org.jetbrains.kotlin.com.intellij.core.CoreApplicationEnvironment
import org.jetbrains.kotlin.com.intellij.core.CoreProjectEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.parsing.KotlinParserDefinition
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtTypeAlias

/** Parses only the files the pruner needs to inspect. No compiler analysis or classpath is required. */
internal object KotlinMembers {
    const val separator = " › "

    private val parser by lazy {
        setupIdeaStandaloneExecution()
        val lifetime = Disposer.newDisposable()
        val application = CoreApplicationEnvironment(lifetime)
        application.registerFileType(KotlinFileType.INSTANCE, KotlinFileType.EXTENSION)
        application.registerParserDefinition(KotlinParserDefinition())
        val project = CoreProjectEnvironment(lifetime, application).project
        KtPsiFactory(project, markGenerated = false)
    }

    data class Member(val key: String, val range: IntRange, val line: Int, val endLine: Int, val removable: Boolean)

    fun parse(text: String) = parser.createFile(text)

    class Scan(text: String, val members: List<Member>) {
        private val starts = lineStarts(text)
        private val length = text.length

        fun at(line: Int, column: Int): Member? {
            val start = starts.getOrNull(line - 1) ?: return null
            val end = starts.getOrNull(line) ?: length
            if (column !in 1..(end - start)) return null
            val offset = start + column - 1
            return members.lastOrNull { offset in it.range }?.takeIf { it.removable }
        }

        fun blank(text: String, keys: Set<String>): String {
            val result = text.toCharArray()
            for (member in members) if (member.removable && member.key in keys) {
                for (offset in member.range) {
                    if (result[offset] != '\n' && result[offset] != '\r') result[offset] = ' '
                }
            }
            return result.concatToString()
        }
    }

    fun scan(text: String): Scan {
        val starts = lineStarts(text)
        fun line(offset: Int): Int {
            val index = starts.binarySearch(offset)
            return if (index >= 0) index + 1 else -index - 1
        }
        val members = buildList {
            fun visit(owner: KtClassOrObject, path: String) {
                if (!canCutMembers(owner)) return
                // A nested class can be removed as a member, but a diagnostic on its primary constructor
                // must take the same fallback as a diagnostic on a top-level class's constructor.
                owner.primaryConstructor?.let {
                    val range = it.textRange.startOffset until it.textRange.endOffset
                    if (!range.isEmpty()) add(Member(path, range, line(range.first), line(range.last), false))
                }
                for ((declaration, label) in labels(owner.declarations)) {
                    val key = "$path$separator$label"
                    val range = declaration.textRange.startOffset until declaration.textRange.endOffset
                    if (range.isEmpty()) continue
                    val removable = safeMember(owner, declaration)
                    add(Member(key, range, line(declaration.textOffset), line(range.last), removable))
                    if (removable && declaration is KtClassOrObject) visit(declaration, key)
                }
            }

            for ((declaration, label) in labels(parse(text.replace('\r', ' ')).declarations)) {
                if (declaration is KtClassOrObject) visit(declaration, label)
            }
        }
        return Scan(text, members)
    }

    private fun lineStarts(text: String): IntArray = buildList {
        add(0)
        for (index in text.indices) if (text[index] == '\n') add(index + 1)
    }.toIntArray()

    private fun canCutMembers(owner: KtClassOrObject) =
        owner !is KtEnumEntry && !owner.hasModifier(KtTokens.EXPECT_KEYWORD) &&
            !owner.hasModifier(KtTokens.ACTUAL_KEYWORD) &&
            (owner !is KtClass || !owner.isInterface() && !owner.isAnnotation())

    private val dataComponent = Regex("component[0-9]+")

    private fun safeMember(owner: KtClassOrObject, declaration: KtDeclaration): Boolean =
        declaration !is KtEnumEntry &&
            !declaration.hasModifier(KtTokens.OVERRIDE_KEYWORD) &&
            !declaration.hasModifier(KtTokens.ABSTRACT_KEYWORD) &&
            !declaration.hasModifier(KtTokens.EXPECT_KEYWORD) &&
            !declaration.hasModifier(KtTokens.ACTUAL_KEYWORD) &&
            !(declaration is KtClass && declaration.isAnnotation()) &&
            !(owner is KtClass && owner.isData() && declaration is KtNamedFunction &&
                dataComponent.matches(declaration.name.orEmpty())) &&
            PsiTreeUtil.findChildOfType(declaration, PsiErrorElement::class.java) == null

    private fun labels(declarations: List<KtDeclaration>): List<Pair<KtDeclaration, String>> {
        val named = declarations.mapNotNull { declaration -> label(declaration)?.let { declaration to it } }
        val duplicates = named.groupingBy { it.second }.eachCount()
        val seen = mutableMapOf<String, Int>()
        return named.map { (declaration, label) ->
            if (duplicates.getValue(label) == 1) declaration to label else {
                val index = seen[label] ?: 0
                seen[label] = index + 1
                declaration to "$label#$index"
            }
        }
    }

    fun label(declaration: KtDeclaration): String? {
        val name = (declaration as? KtNamedDeclaration)?.name
            ?: "Companion".takeIf { declaration is KtObjectDeclaration && declaration.isCompanion() }
            ?: return null
        val keyword = when (declaration) {
            is KtEnumEntry -> "entry"
            is KtObjectDeclaration -> if (declaration.isCompanion()) "companion object" else "object"
            is KtClass -> if (declaration.isInterface()) "interface" else "class"
            is KtNamedFunction -> "fun"
            is KtProperty -> if (declaration.isVar) "var" else "val"
            is KtTypeAlias -> "typealias"
            else -> return null
        }
        val receiver = when (declaration) {
            is KtNamedFunction -> declaration.receiverTypeReference
            is KtProperty -> declaration.receiverTypeReference
            else -> null
        }
        return "$keyword ${receiver?.text?.let { "$it." }.orEmpty()}$name"
    }
}
