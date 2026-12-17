package mirror.cli

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class BodyStubsTest {
    private fun scan(source: String): BodyStubs.Scan {
        val items = KotlinScan.items(source)
        return BodyStubs.scan(source) { line ->
            items.firstOrNull { it.kind == "decl" && line in it.start..it.end && it.name != "preview" }?.key
        }
    }

    private fun bodyAt(scan: BodyStubs.Scan, source: String, token: String): BodyStubs.Body? {
        val lines = source.lines()
        val index = lines.indexOfFirst { token in it }
        check(index >= 0)
        return scan.at(index + 1, lines[index].indexOf(token) + 1)
    }

    @Test fun keepsSignaturesAndReplacesOnlyExecutableBodies() {
        val source = """
            class Owner(val count: Int) : Parent() {
                constructor() : this(0) {
                    unavailableConstructor()
                }
                init {
                    unavailableInit()
                }
                companion object {
                    const val ROUTE = "owner"
                }
                override fun start(parameter: String): Unit {
                    unavailableOverride()
                }
                val value: Int = unavailableInitializer()
                var name: String
                    get() = unavailableGetter()
                    set(value) {
                        unavailableSetter()
                    }
            }
            fun extension(receiver: Int): Int = unavailableExpression()
        """.trimIndent()
        val scan = scan(source)
        val diagnostic = "Example.kt:1 Unresolved reference '${'$'}value'."
        val decisions = listOf("Constructor", "Init()", "Override", "Initializer", "Getter", "Setter", "Expression")
            .associate { checkNotNull(bodyAt(scan, source, "unavailable$it")).key to diagnostic }
        val applied = linkedMapOf<String, String>()
        val rewritten = scan.rewrite(decisions, applied)

        assertEquals(decisions, applied)
        assertEquals(source.lines().size, rewritten.lines().size)
        assertEquals(decisions.keys, scan(rewritten).bodies.map { it.key }.toSet())
        assertContains(rewritten, "constructor() : this(0)")
        assertContains(rewritten, "override fun start(parameter: String): Unit")
        assertContains(rewritten, "const val ROUTE = \"owner\"")
        assertContains(rewritten, "get() = mirror.live.unported(")
        assertContains(rewritten, "set(value) { mirror.live.unported(")
        assertContains(rewritten, "val value: Int = mirror.live.unported(")
        assertContains(rewritten, "'\\${'$'}value'")
    }

    @Test fun leavesUnknownTypesEagerInitializationAndPreviewEntriesToPruning() {
        val source = """
            @UnknownAnnotation
            class Owner : UnknownParent() {
                constructor(value: Int) : this(unknownDelegation()) { println(value) }
                fun UnknownReceiver.run(value: UnknownParameter): UnknownReturn { error("") }
                fun inferred() = unknownExpression()
                val inferred get() = unknownGet()
                val delegated: String by unknownDelegate()
                companion object {
                    val value: Int = unknownCompanion()
                    init { unknownCompanionInit() }
                }
            }
            object Eager {
                val value: Int = unknownObject()
                init { unknownObjectInit() }
            }
            enum class Choice {
                FIRST;
                val value: Int = unknownEnum()
                init { unknownEnumInit() }
            }
            val top: String = unknownTopLevel()
            fun preview() { unknownPreview() }
        """.trimIndent()
        val scan = scan(source)
        for (name in listOf("Annotation", "Parent", "Delegation", "Receiver", "Parameter", "Return",
            "Expression", "Get", "Delegate", "Companion", "CompanionInit", "Object", "ObjectInit",
            "Enum", "EnumInit", "TopLevel", "Preview")
        ) {
            val prefix = if (name in listOf("Annotation", "Parent", "Receiver", "Parameter", "Return")) "Unknown" else "unknown"
            assertNull(bodyAt(scan, source, prefix + name), name)
        }
    }

    @Test fun overloadsOnTheSameLineRemainDistinctAfterRewriting() {
        val source = "class Owner { fun call(x: Int) { badInt() }; fun call(x: String) { badString() } }"
        val scan = scan(source)
        val first = checkNotNull(bodyAt(scan, source, "badInt"))
        val second = checkNotNull(bodyAt(scan, source, "badString"))
        assertNotEquals(first.key, second.key)
        val rewritten = scan.rewrite(mapOf(first.key to "Example.kt:1 badInt"), mutableMapOf())
        assertEquals(second.key, bodyAt(scan(rewritten), rewritten, "badString")?.key)
    }

    @Test fun onlyUnitComposablesDrawAPlaceholder() {
        val source = """
            import androidx.compose.runtime.Composable as Ui
            import androidx.compose.ui.Modifier as LayoutModifier
            @Ui fun chart(modifier: LayoutModifier): kotlin.Unit = missingChart()
            @androidx.compose.runtime.Composable
            fun surface() { missingSurface() }
            @Ui fun model(): String = missingModel()
            fun plain() { missingPlain() }
            @Ui fun inferred() = missingInferred()
        """.trimIndent()
        val scan = scan(source)
        val diagnostic = "Example.kt:3 Unresolved reference 'DeviceView'."
        val bodies = listOf("Chart", "Surface", "Model", "Plain").associate { symbol ->
            checkNotNull(bodyAt(scan, source, "missing$symbol")).key to diagnostic
        }
        val placeholders = mutableSetOf<String>()
        val rewritten = scan.rewrite(bodies, mutableMapOf(), placeholders)
        assertEquals(2, placeholders.size)
        assertContains(rewritten, "= mirror.live.unportedComposable(\"DeviceView\", \"$diagnostic\", `modifier`)")
        assertContains(rewritten, "{ mirror.live.unportedComposable(\"DeviceView\", \"$diagnostic\") }")
        assertContains(rewritten, "fun model(): String = mirror.live.unported(\"$diagnostic\")")
        assertContains(rewritten, "fun plain() { mirror.live.unported(\"$diagnostic\") }")
        assertContains(rewritten, "fun inferred() = missingInferred()")
        val fallback = scan.rewrite(bodies, mutableMapOf(), throwing = placeholders)
        assertContains(fallback, "fun chart(modifier: LayoutModifier): kotlin.Unit = mirror.live.unported(\"$diagnostic\")")
    }
}
