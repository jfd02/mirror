// Android's ui-tooling-preview, with every parameter Android has, so app annotations compile unchanged.
// Values below are copied from androidx.compose.ui:ui-tooling-preview 1.13.
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2019 The Android Open Source Project
// Copyright 2020 The Android Open Source Project
// Copyright 2022 The Android Open Source Project
// Copyright 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package androidx.compose.ui.tooling.preview

import androidx.compose.runtime.Composable

@MustBeDocumented
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Repeatable
annotation class Preview(
    val name: String = "",
    val group: String = "",
    val apiLevel: Int = -1,
    val widthDp: Int = -1,
    val heightDp: Int = -1,
    val locale: String = "",
    val fontScale: Float = 1f,
    val showSystemUi: Boolean = false,
    val showBackground: Boolean = false,
    val backgroundColor: Long = 0,
    val uiMode: Int = 0,
    val device: String = Devices.DEFAULT,
    val wallpaper: Int = Wallpapers.NONE,
)

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class PreviewParameter(val provider: kotlin.reflect.KClass<out PreviewParameterProvider<*>>, val limit: Int = Int.MAX_VALUE)

interface PreviewParameterProvider<T> {
    val values: Sequence<T>
    val count: Int get() = values.count()
    fun getDisplayName(index: Int): String? = null
}

interface PreviewWrapperProvider {
    @Composable
    fun Wrap(content: @Composable () -> Unit)
}

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.CLASS, AnnotationTarget.FILE)
annotation class PreviewWrapper(val wrapper: kotlin.reflect.KClass<out PreviewWrapperProvider>)

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(name = "Light")
@Preview(name = "Dark", uiMode = AndroidUiModes.UI_MODE_NIGHT_YES or AndroidUiModes.UI_MODE_TYPE_NORMAL)
annotation class PreviewLightDark

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(name = "85%", fontScale = 0.85f)
@Preview(name = "100%", fontScale = 1.0f)
@Preview(name = "115%", fontScale = 1.15f)
@Preview(name = "130%", fontScale = 1.3f)
@Preview(name = "150%", fontScale = 1.5f)
@Preview(name = "180%", fontScale = 1.8f)
@Preview(name = "200%", fontScale = 2.0f)
annotation class PreviewFontScale

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(name = "Phone", device = Devices.PHONE, showSystemUi = true)
@Preview(name = "Phone - Landscape", device = "spec:width=411dp,height=891dp,orientation=landscape,dpi=420", showSystemUi = true)
@Preview(name = "Unfolded Foldable", device = Devices.FOLDABLE, showSystemUi = true)
@Preview(name = "Tablet", device = "spec:width=1280dp,height=800dp,dpi=240,orientation=portrait", showSystemUi = true)
@Preview(name = "Tablet - Landscape", device = Devices.TABLET, showSystemUi = true)
@Preview(name = "Desktop", device = Devices.DESKTOP, showSystemUi = true)
annotation class PreviewScreenSizes

@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
@Preview(name = "Red", wallpaper = Wallpapers.RED_DOMINATED_EXAMPLE)
@Preview(name = "Blue", wallpaper = Wallpapers.BLUE_DOMINATED_EXAMPLE)
@Preview(name = "Green", wallpaper = Wallpapers.GREEN_DOMINATED_EXAMPLE)
@Preview(name = "Yellow", wallpaper = Wallpapers.YELLOW_DOMINATED_EXAMPLE)
annotation class PreviewDynamicColors

object AndroidUiModes {
    const val UI_MODE_TYPE_MASK = 15
    const val UI_MODE_TYPE_UNDEFINED = 0
    const val UI_MODE_TYPE_NORMAL = 1
    const val UI_MODE_TYPE_DESK = 2
    const val UI_MODE_TYPE_CAR = 3
    const val UI_MODE_TYPE_TELEVISION = 4
    const val UI_MODE_TYPE_APPLIANCE = 5
    const val UI_MODE_TYPE_WATCH = 6
    const val UI_MODE_TYPE_VR_HEADSET = 7
    const val UI_MODE_NIGHT_MASK = 48
    const val UI_MODE_NIGHT_UNDEFINED = 0
    const val UI_MODE_NIGHT_NO = 16
    const val UI_MODE_NIGHT_YES = 32
}

object Wallpapers {
    const val NONE = -1
    const val RED_DOMINATED_EXAMPLE = 0
    const val GREEN_DOMINATED_EXAMPLE = 1
    const val BLUE_DOMINATED_EXAMPLE = 2
    const val YELLOW_DOMINATED_EXAMPLE = 3
}

object Devices {
    const val DEFAULT = ""
    const val NEXUS_7 = "id:Nexus 7"
    const val NEXUS_7_2013 = "id:Nexus 7 2013"
    const val NEXUS_5 = "id:Nexus 5"
    const val NEXUS_6 = "id:Nexus 6"
    const val NEXUS_9 = "id:Nexus 9"
    const val NEXUS_10 = "name:Nexus 10"
    const val NEXUS_5X = "id:Nexus 5X"
    const val NEXUS_6P = "id:Nexus 6P"
    const val PIXEL_C = "id:pixel_c"
    const val PIXEL = "id:pixel"
    const val PIXEL_XL = "id:pixel_xl"
    const val PIXEL_2 = "id:pixel_2"
    const val PIXEL_2_XL = "id:pixel_2_xl"
    const val PIXEL_3 = "id:pixel_3"
    const val PIXEL_3_XL = "id:pixel_3_xl"
    const val PIXEL_3A = "id:pixel_3a"
    const val PIXEL_3A_XL = "id:pixel_3a_xl"
    const val PIXEL_4 = "id:pixel_4"
    const val PIXEL_4_XL = "id:pixel_4_xl"
    const val PIXEL_4A = "id:pixel_4a"
    const val PIXEL_5 = "id:pixel_5"
    const val PIXEL_6 = "id:pixel_6"
    const val PIXEL_6_PRO = "id:pixel_6_pro"
    const val PIXEL_6A = "id:pixel_6a"
    const val PIXEL_7 = "id:pixel_7"
    const val PIXEL_7_PRO = "id:pixel_7_pro"
    const val PIXEL_7A = "id:pixel_7a"
    const val PIXEL_8 = "id:pixel_8"
    const val PIXEL_8_PRO = "id:pixel_8_pro"
    const val PIXEL_8A = "id:pixel_8a"
    const val PIXEL_9 = "id:pixel_9"
    const val PIXEL_9_PRO = "id:pixel_9_pro"
    const val PIXEL_9_PRO_FOLD = "id:pixel_9_pro_fold"
    const val PIXEL_9_PRO_XL = "id:pixel_9_pro_xl"
    const val PIXEL_FOLD = "id:pixel_fold"
    const val PIXEL_TABLET = "id:pixel_tablet"
    const val AUTOMOTIVE_1024p = "id:automotive_1024p_landscape"
    const val WEAR_OS_LARGE_ROUND = "id:wearos_large_round"
    const val WEAR_OS_SMALL_ROUND = "id:wearos_small_round"
    const val WEAR_OS_SQUARE = "id:wearos_square"
    const val WEAR_OS_RECT = "id:wearos_rect"
    const val PHONE = "spec:width=411dp,height=891dp"
    const val FOLDABLE = "spec:width=673dp,height=841dp"
    const val TABLET = "spec:width=1280dp,height=800dp,dpi=240"
    const val DESKTOP = "spec:width=1920dp,height=1080dp,dpi=160"
    const val TV_720p = "spec:width=1280dp,height=720dp"
    const val TV_1080p = "spec:width=1920dp,height=1080dp"
}
