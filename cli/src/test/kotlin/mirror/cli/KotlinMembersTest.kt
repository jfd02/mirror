package mirror.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KotlinMembersTest {
    @Test fun blanksOnlyTheFailingPropertyIncludingItsAnnotationsAndGetter() {
        val source = """
            package example

            object Constants {
                const val TITLE = "Preview"
                val SAMPLES = arrayOf(1, 2, 3)
                @Deprecated(
                    message = "Old",
                )
                val ENCODED: String
                    get() = brokenEncoder(
                        ${"\"\"\""}{
                        val fakeDeclaration = "}"
                        }${"\"\"\""},
                    )
                fun display() = TITLE + SAMPLES.first()
            }
        """.trimIndent()
        val scan = KotlinMembers.scan(source)
        val bad = assertNotNull(at(scan, source, "brokenEncoder"))
        assertEquals("object Constants › val ENCODED", bad.key)
        assertEquals(bad, at(scan, source, "message ="))
        val remaining = scan.blank(source, setOf(bad.key))
        assertEquals(source.length, remaining.length)
        assertEquals(source.lines().size, remaining.lines().size)
        assertEquals(source.lines().lastIndex - 1, remaining.lines().indexOfFirst { "fun display" in it })
        assertTrue("const val TITLE" in remaining && "val SAMPLES" in remaining && "fun display" in remaining)
        assertFalse("Deprecated" in remaining || "ENCODED" in remaining || "brokenEncoder" in remaining)
    }

    @Test fun findsTheInnermostMemberAndKeepsOverloadKeysWhenBlankingBoth() {
        val source = """
            class Screen {
                companion object { val label = unknownLabel(); const val visible = "Available" }
                object Nested {
                    fun draw(arg: MissingType) = 0
                    fun draw(arg: Int) = missingFunction(arg)
                    class Renderer : MissingParent
                }
            }
        """.trimIndent()
        val scan = KotlinMembers.scan(source)
        val label = assertNotNull(at(scan, source, "unknownLabel"))
        val first = assertNotNull(at(scan, source, "MissingType"))
        val second = assertNotNull(at(scan, source, "missingFunction"))
        val nested = assertNotNull(at(scan, source, "MissingParent"))
        assertEquals("class Screen › companion object Companion › val label", label.key)
        assertEquals("class Screen › object Nested › fun draw#0", first.key)
        assertEquals("class Screen › object Nested › fun draw#1", second.key)
        assertEquals("class Screen › object Nested › class Renderer", nested.key)
        val remaining = scan.blank(source, setOf(label.key, first.key, second.key, nested.key))
        assertTrue("const val visible" in remaining)
        assertFalse("label" in remaining || "fun draw" in remaining || "class Renderer" in remaining)
    }

    @Test fun fallsBackForStructuralMembersAndKeepsUnrelatedMembersEligible() {
        val source = """
            interface Contract { fun render(): String }
            open class Base {
                open fun defaultLabel() = "label"
            }
            class Screen(val input: MissingConstructorType) : Base(), Contract {
                override fun render() = missingInterfaceImplementation()
                override fun defaultLabel() = missingBaseImplementation()
                val eligible = missingOrdinaryProperty()
            }
            abstract class Parent { abstract fun required(): MissingAbstractType }
            enum class Kind(val text: String) {
                First(missingEntry());
                val extra = missingEnumProperty()
            }
            data class Entry(val value: Int) {
                operator fun component2() = missingComponent()
            }
            annotation class Marker(val value: MissingAnnotationType = missingAnnotationDefault())
            expect class Platform {
                fun name(): MissingExpectedType
            }
            actual class Platform {
                actual fun name() = missingActualImplementation()
                val ordinary = stillPartOfActualClass()
            }
            class Outer { class Inner(val input: MissingNestedConstructorType) }
        """.trimIndent()
        val scan = KotlinMembers.scan(source)
        for (name in listOf("MissingConstructorType", "missingInterfaceImplementation", "missingBaseImplementation",
            "MissingAbstractType", "missingEntry", "missingComponent", "MissingAnnotationType", "missingAnnotationDefault",
            "MissingExpectedType", "missingActualImplementation", "stillPartOfActualClass", "MissingNestedConstructorType")) {
            assertNull(at(scan, source, name), name)
        }
        assertEquals("class Screen › val eligible", at(scan, source, "missingOrdinaryProperty")?.key)
        assertEquals("class Kind › val extra", at(scan, source, "missingEnumProperty")?.key)
    }

    private fun at(scan: KotlinMembers.Scan, source: String, name: String): KotlinMembers.Member? {
        val line = source.lines().indexOfFirst { name in it }
        return scan.at(line + 1, source.lines()[line].indexOf(name) + 1)
    }
}
