package mirror.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class CompanionImportsTest {
    private val imports = CompanionImports.fromSources(sequenceOf("""
        package probe.framework
        class Container {
            companion object Factory {
                const val DEFAULT = 1
                fun create() = Container()
                private const val INTERNAL = 2
                fun String.decorate() = this
            }
            class Nested {
                companion object { const val FLAGS = 3 }
            }
        }
        object Utilities { const val VALUE = 4 }
    """.trimIndent()))

    @Test fun rewritesOnlyDeclaredCompanionMembers() {
        assertEquals("import probe.framework.Container.Factory.DEFAULT as Example // explanation",
            imports.rewrite("import probe.framework.Container.DEFAULT as Example // explanation"))
        assertEquals("import probe.framework.Container.Factory.create",
            imports.rewrite("import probe.framework.Container.create"))
        assertEquals("import probe.framework.Container.Nested.Companion.FLAGS",
            imports.rewrite("import probe.framework.Container.Nested.FLAGS"))
        for (qualifiedName in listOf("Container.Nested", "Container.MISSING", "Container.INTERNAL", "Container.decorate",
            "Container.Factory.DEFAULT", "Utilities.VALUE")) {
            val statement = "import probe.framework.$qualifiedName"
            assertEquals(statement, imports.rewrite(statement))
        }
    }
}
