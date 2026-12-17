package mirror.cli

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BitmapUsageTest {
    @Test fun prunedCallLeavesAnImportButNeedsNoPreload() {
        val usage = Live.BitmapUsage()
        usage.observe("""
            import android.graphics.BitmapFactory
            // BitmapFactory.decodeResource(resources, id)
            val label = "openRawResource"
            fun fromBytes(bytes: ByteArray) = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        """.trimIndent())
        assertFalse(usage.preload)
    }

    @Test fun synchronousAccessSurvivingInAnyFileStillPreloads() {
        val usage = Live.BitmapUsage()
        usage.observe("fun image(id: Int) = resources.openRawResource(id)")
        usage.observe("fun read() = android.graphics.BitmapFactory.decodeStream(image(1))")
        assertTrue(usage.preload)
        // Each compiler round must decide independently.
        assertFalse(Live.BitmapUsage().preload)
    }

    @Test fun templateExpressionsAndAliasesCount() {
        val usage = Live.BitmapUsage()
        usage.observe("""
            import android.graphics.BitmapFactory as Factory
            val label = "${'$'}{Factory.decodeResource(resources, id)}"
        """.trimIndent())
        assertTrue(usage.preload)
    }
}
