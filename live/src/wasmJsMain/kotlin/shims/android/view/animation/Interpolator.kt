package android.view.animation

fun interface Interpolator {
    fun getInterpolation(input: Float): Float
}
