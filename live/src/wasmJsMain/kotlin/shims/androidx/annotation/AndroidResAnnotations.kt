package androidx.annotation

// The Android-only members of androidx.annotation (the wasm klib has the rest).

annotation class AnimRes
annotation class AnimatorRes
annotation class AnyRes
annotation class ArrayRes
annotation class AttrRes
annotation class BoolRes
annotation class ColorRes
annotation class DimenRes
annotation class DrawableRes
annotation class FontRes
annotation class FractionRes
annotation class IdRes
annotation class IntegerRes
annotation class InterpolatorRes
annotation class LayoutRes
annotation class MenuRes
annotation class NavigationRes
annotation class PluralsRes
annotation class RawRes
annotation class StringRes
annotation class StyleRes
annotation class StyleableRes
annotation class TransitionRes
annotation class XmlRes
annotation class Px
annotation class Keep
annotation class NonNull
annotation class Nullable
annotation class ChecksSdkIntAtLeast(val api: Int = -1, val codename: String = "", val parameter: Int = -1, val lambda: Int = -1)
annotation class Dimension(val unit: Int = 1) {
    companion object {
        const val DP = 0
        const val PX = 1
        const val SP = 2
    }
}

@Retention(AnnotationRetention.BINARY)
annotation class RequiresApi(val value: Int = 1, val api: Int = 1)
