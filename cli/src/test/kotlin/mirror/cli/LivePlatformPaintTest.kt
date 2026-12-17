package mirror.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class LivePlatformPaintTest {
    @Test
    fun adaptsQualifiedAndImplicitCallsAndNativePaintImports() {
        val input = """
            package fixture
            import androidx.compose.ui.graphics.Paint as ComposePaint
            import androidx.compose.ui.graphics.NativePaint
            import androidx.compose.ui.graphics.NativePaint as PlatformPaint

            val paint: NativePaint = ComposePaint().asFrameworkPaint()
            val platform: PlatformPaint = ComposePaint().apply { asFrameworkPaint().maskFilter = filter }
                .asFrameworkPaint(
                )
            val qualified: androidx.compose.ui.graphics.NativePaint = paint
            val label = "asFrameworkPaint() and androidx.compose.ui.graphics.NativePaint"
            // asFrameworkPaint() and androidx.compose.ui.graphics.NativePaint
        """.trimIndent()

        assertEquals(
            input.replace("import androidx.compose.ui.graphics.NativePaint\n", "import mirror.compat.FrameworkPaint as NativePaint\n")
                .replace("import androidx.compose.ui.graphics.NativePaint as PlatformPaint", "import mirror.compat.FrameworkPaint as PlatformPaint")
                .replace("val qualified: androidx.compose.ui.graphics.NativePaint", "val qualified: mirror.compat.FrameworkPaint")
                .replace(".asFrameworkPaint(", ".asAndroidFrameworkPaint(")
                .replace("{ asFrameworkPaint()", "{ asAndroidFrameworkPaint()"),
            LivePlatformTypes.adapt(input),
        )
    }

    @Test
    fun resolvesStarImportedNativePaint() {
        val input = """
            package fixture
            import androidx.compose.ui.graphics.*
            fun draw(paint: NativePaint) = Unit
        """.trimIndent()

        assertEquals(
            input.replace("graphics.*", "graphics.*; import mirror.compat.FrameworkPaint as NativePaint"),
            LivePlatformTypes.adapt(input),
        )
        val explicitImport = input.replace("graphics.*", "graphics.*\nimport fixture.graphics.NativePaint")
        assertEquals(explicitImport, LivePlatformTypes.adapt(explicitImport))
    }
}
