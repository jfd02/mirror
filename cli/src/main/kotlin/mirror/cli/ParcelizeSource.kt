package mirror.cli

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty

/** Generates the preview-side Parcelable members Kotlin's Android-only Parcelize plugin emits. */
internal object ParcelizeSource {
    private val primitives = mapOf(
        "Int" to "Int", "Long" to "Long", "Float" to "Float", "Double" to "Double",
        "Byte" to "Byte", "Boolean" to "Boolean", "Short" to "Int", "Char" to "Int",
    )
    private val strings = setOf("String", "CharSequence")

    fun types(text: String): Set<String> {
        if ("Parcelize" !in text) return emptySet()
        return parcelizedClasses(KotlinMembers.parse(text)).mapNotNullTo(linkedSetOf()) { it.fqName?.asString() }
    }

    fun expand(text: String, knownTypes: Set<String>): String {
        if ("Parcelize" !in text && "parcelableCreator" !in text) return text
        val file = KotlinMembers.parse(text)
        val imports = file.importDirectives.filterNot { it.isAllUnder }.associate {
            it.importedFqName?.asString() to it.importedName?.asString()
        }
        val ignored = imports["kotlinx.parcelize.IgnoredOnParcel"] ?: "IgnoredOnParcel"
        val factory = imports["kotlinx.parcelize.parcelableCreator"] ?: "parcelableCreator"
        val factoryImported = "kotlinx.parcelize.parcelableCreator" in imports ||
            file.importDirectives.any { it.isAllUnder && it.importedFqName?.asString() == "kotlinx.parcelize" }
        val edits = mutableListOf<Pair<IntRange, String>>()
        val classes = mutableSetOf<String>()

        fun insert(offset: Int, code: String) {
            edits += (offset until offset) to code
        }

        for (declaration in parcelizedClasses(file)) {
            val name = declaration.nameIdentifier?.text ?: continue
            val restricted = declaration.modifierList?.node?.getChildren(KtTokens.MODIFIER_KEYWORDS)
                ?.any { it.text in setOf("inner", "abstract", "sealed") } == true
            if (declaration.typeParameters.isNotEmpty() || restricted) continue

            val companion = declaration.declarations.filterIsInstance<KtObjectDeclaration>().firstOrNull { it.isCompanion() }
            if (companion?.declarations?.filterIsInstance<KtProperty>()?.any { it.name == "CREATOR" } == true) continue
            val custom = companion?.superTypeListEntries?.any {
                it.typeReference?.text?.substringBefore('<')?.substringAfterLast('.') == "Parceler"
            } == true
            val properties = declaration.primaryConstructorParameters.filterNot {
                it.annotationEntries.any { annotation -> annotation.shortName?.asString() == ignored }
            }
            if (!custom && properties.any { !it.hasValOrVar() || it.nameIdentifier == null || it.typeReference == null }) continue
            val singleton = declaration is KtObjectDeclaration
            val arguments = properties.joinToString(", ") { property ->
                "${property.nameIdentifier!!.text} = ${read(property.typeReference!!.text)}"
            }
            val constructor = when {
                custom -> "Companion.create(source)"
                singleton -> name
                else -> "$name($arguments)"
            }
            val writer = if (custom) "with(Companion) { this@$name.write(dest, flags) };"
                else properties.joinToString(" ") { write(it.typeReference!!.text, "this.${it.nameIdentifier!!.text}") }
            val creator = listOf(
                "val CREATOR: android.os.Parcelable.Creator<$name> = object : android.os.Parcelable.Creator<$name> {",
                "override fun createFromParcel(source: android.os.Parcel): $name = $constructor;",
                "override fun newArray(size: Int): Array<$name?> = arrayOfNulls(size)",
                "}.also { android.os.Parcel.registerCreator($name::class, it) };",
            ).joinToString(" ")
            val functions = declaration.declarations.filterIsInstance<KtNamedFunction>().map { it.name }.toSet()
            val members = buildString {
                if ("describeContents" !in functions) append("override fun describeContents(): Int = 0; ")
                if ("writeToParcel" !in functions) {
                    append("override fun writeToParcel(dest: android.os.Parcel, flags: Int) { ")
                    append("android.os.Parcel.registerCreator($name::class, CREATOR); ")
                    append(writer)
                    append(" }; ")
                }
            }

            val companionCode = when {
                singleton -> creator
                companion == null -> "companion object { $creator }"
                else -> {
                    val brace = companion.body?.rBrace
                    if (brace == null) insert(companion.textRange.endOffset, " { $creator }")
                    else insert(brace.textOffset, " $creator ")
                    ""
                }
            }
            val brace = declaration.body?.rBrace
            if (brace == null) insert(declaration.textRange.endOffset, " { $members $companionCode }")
            else insert(brace.textOffset, " $members $companionCode ")
            classes += name.trim('`')
        }

        if (classes.isNotEmpty() || knownTypes.isNotEmpty()) {
            for (call in PsiTreeUtil.findChildrenOfType(file, KtCallExpression::class.java)) {
                if (call.calleeExpression?.text != factory || call.valueArguments.isNotEmpty()) continue
                val type = call.typeArguments.singleOrNull()?.typeReference?.text ?: continue
                if (type.substringAfterLast('.').trim('`') !in classes && !resolvesType(file, type, knownTypes)) continue
                val qualified = (call.parent as? KtDotQualifiedExpression)?.takeIf { it.selectorExpression == call }
                if (qualified == null && !factoryImported || qualified != null && qualified.receiverExpression.text != "kotlinx.parcelize") continue
                val expression = qualified ?: call
                edits += (expression.textRange.startOffset until expression.textRange.endOffset) to "$type.CREATOR"
            }
        }

        val result = StringBuilder(text)
        for ((range, code) in edits.sortedByDescending { it.first.first }) {
            result.replace(range.first, range.last + 1, code)
        }
        return result.toString()
    }

    private fun parcelizedClasses(file: KtFile): List<KtClassOrObject> {
        val import = file.importDirectives.firstOrNull { it.importedFqName?.asString() == "kotlinx.parcelize.Parcelize" }
        val star = file.importDirectives.any { it.isAllUnder && it.importedFqName?.asString() == "kotlinx.parcelize" }
        val marker = import?.importedName?.asString() ?: "Parcelize".takeIf { star }
        return PsiTreeUtil.findChildrenOfType(file, KtClassOrObject::class.java).filter { declaration ->
            declaration.annotationEntries.any {
                marker != null && it.shortName?.asString() == marker || it.typeReference?.text == "kotlinx.parcelize.Parcelize"
            }
        }
    }

    private fun resolvesType(file: KtFile, type: String, knownTypes: Set<String>): Boolean {
        val name = type.replace("`", "")
        if (name in knownTypes || "${file.packageFqName.asString()}.$name" in knownTypes) return true
        val first = name.substringBefore('.')
        val rest = name.removePrefix(first)
        return file.importDirectives.any {
            val path = it.importedFqName?.asString() ?: return@any false
            if (it.isAllUnder) "$path.$name" in knownTypes
            else it.importedName?.asString() == first && "$path$rest" in knownTypes
        }
    }

    private fun write(type: String, value: String): String {
        val name = type.removeSuffix("?").removePrefix("kotlin.")
        val kind = primitives[name]
        if (kind != null) {
            val nullable = type.endsWith('?')
            val present = if (nullable) "checkNotNull($value)" else value
            val argument = when (name) {
                "Short" -> "$present.toInt()"
                "Char" -> "$present.code"
                else -> present
            }
            val write = "dest.write$kind($argument);"
            return if (nullable) "if ($value == null) dest.writeInt(0) else { dest.writeInt(1); $write };" else write
        }
        return when {
            name in strings -> "dest.writeString($value${if (name == "CharSequence") "?.toString()" else ""});"
            name == "ByteArray" -> "dest.writeByteArray($value);"
            name == "IntArray" -> "dest.writeIntArray($value);"
            else -> "dest.writeValue($value);"
        }
    }

    private fun read(type: String): String {
        val name = type.removeSuffix("?").removePrefix("kotlin.")
        val kind = primitives[name]
        if (kind != null) {
            val getter = "source.read$kind()" + when (name) {
                "Short" -> ".toShort()"
                "Char" -> ".toChar()"
                else -> ""
            }
            return if (type.endsWith('?')) "if (source.readInt() == 0) null else $getter" else getter
        }
        val getter = when {
            name in strings -> "source.readString()"
            name == "ByteArray" -> "source.createByteArray()"
            name == "IntArray" -> "source.createIntArray()"
            else -> return "source.readValue(null) as $type"
        }
        return if (type.endsWith('?')) getter else "checkNotNull($getter)"
    }
}
