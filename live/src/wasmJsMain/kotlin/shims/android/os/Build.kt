package android.os

object Build {
    object VERSION {
        const val SDK_INT: Int = 37
        const val SDK_INT_FULL: Int = VERSION_CODES_FULL.CINNAMON_BUN
        const val RELEASE: String = "17"
    }

    object VERSION_CODES {
        const val LOLLIPOP = 21
        const val M = 23
        const val N = 24
        const val N_MR1 = 25
        const val O = 26
        const val O_MR1 = 27
        const val P = 28
        const val Q = 29
        const val R = 30
        const val S = 31
        const val S_V2 = 32
        const val TIRAMISU = 33
        const val UPSIDE_DOWN_CAKE = 34
        const val VANILLA_ICE_CREAM = 35
        const val BAKLAVA = 36
        const val CINNAMON_BUN = 37
    }

    // API 37 encodes major * 100000 + minor.
    object VERSION_CODES_FULL {
        const val VANILLA_ICE_CREAM = 3500000
        const val BAKLAVA = 3600000
        const val BAKLAVA_1 = 3600001
        const val CINNAMON_BUN = 3700000
    }

    // build.prop from android-all-instrumented 17-robolectric-16653203-i7.
    const val ID = "CLR2.260407.049"
    const val DISPLAY = "robolectric 17 CLR2.260407.049"
    const val MANUFACTURER = "robolectric"
    const val MODEL = "robolectric"
    const val BRAND = "robolectric"
    const val PRODUCT = "robolectric"
    const val DEVICE = "robolectric"
    const val HARDWARE = "robolectric"
    const val TAGS = "robolectric"
    const val FINGERPRINT = "robolectric"
}
