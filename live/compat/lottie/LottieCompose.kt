package com.airbnb.lottie.compose

import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.airbnb.lottie.AsyncUpdates
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.RenderMode
import mirror.live.AppResources
import mirror.live.LocalImageLoads
import mirror.live.fetchText
import mirror.live.previewModule
import io.github.alexzhirkevich.compottie.LottieClipSpec as PlatformClip
import io.github.alexzhirkevich.compottie.LottieComposition as PlatformComposition
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState as animatePlatformComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

sealed interface LottieCompositionSpec {
    data class RawRes(val resId: Int) : LottieCompositionSpec
    data class Url(val url: String) : LottieCompositionSpec
    data class File(val fileName: String) : LottieCompositionSpec
    data class Asset(val assetName: String) : LottieCompositionSpec
    data class JsonString(val jsonString: String) : LottieCompositionSpec
    data class ContentProvider(val uri: Uri) : LottieCompositionSpec
}

interface LottieCompositionResult : State<LottieComposition?> {
    val error: Throwable?
    val isLoading: Boolean
    val isComplete: Boolean
    val isFailure: Boolean
    val isSuccess: Boolean
    suspend fun await(): LottieComposition
}

suspend fun LottieCompositionResult.awaitOrNull(): LottieComposition? =
    try { await() } catch (error: CancellationException) { throw error } catch (_: Throwable) { null }

private class CompositionResult : LottieCompositionResult {
    private val result = CompletableDeferred<LottieComposition>()
    override var value by mutableStateOf<LottieComposition?>(null)
        private set
    override var error by mutableStateOf<Throwable?>(null)
        private set
    override val isLoading: Boolean get() = !isComplete
    override val isComplete: Boolean get() = isSuccess || isFailure
    override val isFailure: Boolean get() = error != null
    override val isSuccess: Boolean get() = value != null
    override suspend fun await(): LottieComposition = result.await()

    fun complete(composition: LottieComposition) {
        value = composition
        result.complete(composition)
    }

    fun fail(cause: Throwable) {
        error = cause
        result.completeExceptionally(cause)
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun rememberLottieComposition(
    spec: LottieCompositionSpec,
    imageAssetsFolder: String? = null,
    fontAssetsFolder: String = "fonts/",
    fontFileExtension: String = ".ttf",
    cacheKey: String? = "__LottieInternalDefaultCacheKey__",
    onRetry: suspend (failCount: Int, previousException: Throwable) -> Boolean = { _, _ -> false },
): LottieCompositionResult {
    val module = previewModule
    val resources = LocalImageLoads.current
    val result = remember(spec, module, cacheKey) { CompositionResult() }
    LaunchedEffect(result) {
        if (result.isComplete) return@LaunchedEffect
        if (resources != null) resources.pendingDrawables++
        try {
            var attempts = 0
            while (true) {
                try {
                    val source = when (spec) {
                        is LottieCompositionSpec.RawRes -> AppResources.rawPath(spec.resId)?.let { fetchText(it) }
                        is LottieCompositionSpec.Asset -> AppResources.assetPath(module, spec.assetName)?.let { fetchText(it) }
                        is LottieCompositionSpec.JsonString -> spec.jsonString
                        else -> null
                    }
                    requireNotNull(source) { "Lottie composition source is unavailable in this preview" }
                    result.complete(LottieComposition(PlatformComposition.parse(source)))
                    break
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    if (!onRetry(++attempts, error)) {
                        result.fail(error)
                        break
                    }
                }
            }
        } finally {
            if (resources != null) resources.pendingDrawables--
        }
    }
    return result
}

sealed class LottieClipSpec {
    internal abstract fun platform(): PlatformClip

    data class Frame(val min: Int? = null, val max: Int? = null, val maxInclusive: Boolean = true) : LottieClipSpec() {
        override fun platform() = PlatformClip.Frame(min, max, maxInclusive)
    }
    data class Progress(val min: Float = 0f, val max: Float = 1f) : LottieClipSpec() {
        override fun platform() = PlatformClip.Progress(min, max)
    }
    data class Markers(val min: String? = null, val max: String? = null, val maxInclusive: Boolean = true) : LottieClipSpec() {
        override fun platform() = PlatformClip.Markers(min, max, maxInclusive)
    }
    data class Marker(val marker: String) : LottieClipSpec() {
        override fun platform() = PlatformClip.Marker(marker)
    }
}

typealias LottieAnimationState = io.github.alexzhirkevich.compottie.LottieAnimationState
typealias LottieCancellationBehavior = io.github.alexzhirkevich.compottie.LottieCancellationBehavior
typealias LottieDynamicProperties = io.github.alexzhirkevich.compottie.dynamic.LottieDynamicProperties

object LottieConstants { const val IterateForever = Int.MAX_VALUE }

@Suppress("UNUSED_PARAMETER")
@Composable
fun animateLottieCompositionAsState(
    composition: LottieComposition?,
    isPlaying: Boolean = true,
    restartOnPlay: Boolean = true,
    reverseOnRepeat: Boolean = false,
    clipSpec: LottieClipSpec? = null,
    speed: Float = 1f,
    iterations: Int = 1,
    cancellationBehavior: LottieCancellationBehavior = LottieCancellationBehavior.Immediately,
    ignoreSystemAnimatorScale: Boolean = false,
    useCompositionFrameRate: Boolean = false,
): LottieAnimationState = animatePlatformComposition(
    composition?.delegate, isPlaying, restartOnPlay, reverseOnRepeat, clipSpec?.platform(), speed, iterations,
    cancellationBehavior, useCompositionFrameRate,
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun LottieAnimation(
    composition: LottieComposition?,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    outlineMasksAndMattes: Boolean = false,
    applyOpacityToLayers: Boolean = false,
    applyShadowToLayers: Boolean = true,
    enableMergePaths: Boolean = false,
    renderMode: RenderMode = RenderMode.AUTOMATIC,
    maintainOriginalImageBounds: Boolean = false,
    dynamicProperties: LottieDynamicProperties? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    clipToCompositionBounds: Boolean = true,
    clipTextToBoundingBox: Boolean = false,
    fontMap: Map<String, Typeface>? = null,
    asyncUpdates: AsyncUpdates = AsyncUpdates.AUTOMATIC,
    safeMode: Boolean = false,
) {
    if (composition == null) {
        Box(modifier)
        return
    }
    val painter = rememberLottiePainter(composition.delegate, progress, dynamicProperties = dynamicProperties,
        applyOpacityToLayers = applyOpacityToLayers, enableMergePaths = enableMergePaths,
        clipToCompositionBounds = clipToCompositionBounds, clipTextToBoundingBoxes = clipTextToBoundingBox)
    Image(painter, null, modifier, alignment, contentScale)
}

@Composable
fun LottieAnimation(
    composition: LottieComposition?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    restartOnPlay: Boolean = true,
    clipSpec: LottieClipSpec? = null,
    speed: Float = 1f,
    iterations: Int = 1,
    reverseOnRepeat: Boolean = false,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val progress by animateLottieCompositionAsState(composition, isPlaying, restartOnPlay, reverseOnRepeat, clipSpec, speed, iterations)
    LottieAnimation(composition, { progress }, modifier, alignment = alignment, contentScale = contentScale)
}
