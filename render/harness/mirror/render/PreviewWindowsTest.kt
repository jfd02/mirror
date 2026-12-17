package mirror.render

import android.app.Application
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewWindowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun roundWearDeviceUsesWatchConfiguration() {
        val spec = Spec(AndroidPreviewInfo(device = "id:wearos_small_round"))
        assertEquals(192, spec.screenWidthDp)
        assertEquals(192, spec.screenHeightDp)
        RuntimeEnvironment.setQualifiers(spec.qualifiers)
        val config = RuntimeEnvironment.getApplication().resources.configuration
        assertEquals(Configuration.UI_MODE_TYPE_WATCH, config.uiMode and Configuration.UI_MODE_TYPE_MASK)
        assertTrue(config.isScreenRound)
    }

    @Test
    fun repeatedDrawsPreservePreviewAlpha() {
        val spec = Spec(AndroidPreviewInfo(widthDp = 40, heightDp = 40))
        RuntimeEnvironment.setQualifiers(spec.qualifiers)
        launchPreviewActivity().use { scenario ->
            compose.mainClock.autoAdvance = false
            scenario.onActivity { activity ->
                activity.window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
                activity.setContent {
                    Frame(spec, mutableSetOf()) {
                        Box(Modifier.size(20.dp).background(Color.Red.copy(alpha = 0.5f)))
                    }
                }
            }
            compose.advancePreviewClock()
            val target = compose.onNodeWithTag(Inspector.ROOT_TAG)
            repeat(2) {
                val image = target.captureToImage().asAndroidBitmap()
                assertEquals(128, AndroidColor.alpha(image.getPixel(10, 10)))
                assertEquals(AndroidColor.TRANSPARENT, image.getPixel(60, 60))
                image.recycle()
            }
        }
    }

    @Test
    fun subcomposedEffectReceivesFirstPreviewFrame() {
        val spec = Spec(AndroidPreviewInfo())
        RuntimeEnvironment.setQualifiers(spec.qualifiers)
        val received = mutableListOf<Long>()
        launchPreviewActivity().use { scenario ->
            compose.mainClock.autoAdvance = false
            scenario.onActivity { activity ->
                activity.setContent {
                    Frame(spec, mutableSetOf()) {
                        SubcomposeLayout { constraints ->
                            val child = subcompose(Unit) {
                                LaunchedEffect(Unit) {
                                    repeat(2) { withFrameNanos { received += it / 1_000_000 } }
                                }
                                Box(Modifier.size(20.dp))
                            }.single().measure(constraints)
                            layout(child.width, child.height) { child.place(0, 0) }
                        }
                    }
                }
            }
            val start = compose.mainClock.currentTime
            compose.advancePreviewClock()
            assertEquals(listOf(start + 16, start + 32), received)
        }
    }

    @Test
    fun standaloneDialogCapturesItsOwnPixels() = capture({
        Box(Modifier.testTag(Inspector.ROOT_TAG)) {
            Dialog(onDismissRequest = {}) {
                Box(Modifier.size(100.dp, 60.dp).background(Color.Red))
            }
        }
    }) { windows ->
        val image = windows.capture()
        assertEquals(200, image.width)
        assertEquals(120, image.height)
        assertEquals(AndroidColor.RED, image.getPixel(100, 60))
        image.recycle()
    }

    @Test
    fun popupRetainsItsHostAndScreenPosition() = capture({
        Box(Modifier.testTag(Inspector.ROOT_TAG).size(120.dp, 120.dp).background(Color.Blue)) {
            Popup(alignment = Alignment.TopStart, offset = IntOffset(30, 40)) {
                Box(Modifier.size(20.dp, 10.dp).background(Color.Green))
            }
        }
    }) { windows ->
        val image = windows.capture()
        assertEquals(240, image.width)
        assertEquals(240, image.height)
        assertEquals(AndroidColor.BLUE, image.getPixel(2, 2))
        assertEquals(windows.metadata.toString(), AndroidColor.GREEN, image.getPixel(32, 42))
        image.recycle()
    }

    @Test
    fun dialogDimsTheHostOutsideItsContent() = capture({
        Box(Modifier.testTag(Inspector.ROOT_TAG).size(411.dp, 891.dp).background(Color.White)) {
            Dialog(onDismissRequest = {}) {
                Box(Modifier.size(100.dp, 60.dp).background(Color.Red))
            }
        }
    }) { windows ->
        val image = windows.capture()
        assertEquals(822, image.width)
        assertEquals(1782, image.height)
        assertEquals(AndroidColor.RED, image.getPixel(411, 891))
        val dimmed = image.getPixel(2, 2)
        assertEquals(255, AndroidColor.alpha(dimmed))
        check(AndroidColor.red(dimmed) in 1..254) { "Expected the window dim over white, got ${Integer.toHexString(dimmed)}" }
        image.recycle()
    }

    @Test
    fun wrapContentDialogTriesThePreferredAndroidWidth() = capture({
        Box(Modifier.testTag(Inspector.ROOT_TAG)) {
            Dialog(onDismissRequest = {}) {
                Box(Modifier.fillMaxWidth().height(60.dp).background(Color.Red))
            }
        }
    }) { windows ->
        val image = windows.capture()
        assertEquals(640, image.width)
        assertEquals(120, image.height)
        assertEquals(AndroidColor.RED, image.getPixel(320, 60))
        image.recycle()
    }

    private fun capture(content: @Composable () -> Unit, assertWindows: (PreviewWindows) -> Unit) {
        RuntimeEnvironment.setQualifiers("en-rUS-w411dp-h891dp-notnight-xhdpi")
        launchPreviewActivity().use { scenario ->
            compose.mainClock.autoAdvance = false
            scenario.onActivity { it.setContent(content = content) }
            compose.advancePreviewClock()
            val rootNodes = compose.onAllNodes(isRoot(), useUnmergedTree = true)
            var roots = rootNodes.fetchSemanticsNodes()
            if (compose.runOnIdle { PreviewWindows.fitDialogs(roots) }) roots = rootNodes.fetchSemanticsNodes()
            val host = compose.onNodeWithTag(Inspector.ROOT_TAG, useUnmergedTree = true).fetchSemanticsNode()
            compose.runOnIdle {
                val windows = PreviewWindows.find(host, roots)
                assertNotNull(windows)
                assertWindows(checkNotNull(windows))
            }
        }
    }
}
