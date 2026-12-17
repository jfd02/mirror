package mirror.cli

import kotlin.test.*

class NavigationHostTest {
    private val scope = """
        import androidx.compose.animation.SharedTransitionScope
        public val LocalTransition = compositionLocalOf<SharedTransitionScope?> { null }
    """.trimIndent()
    private val visibility = """
        import androidx.compose.animation.AnimatedVisibilityScope
        internal val LocalVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }
    """.trimIndent()

    private fun NavigationHost.add(source: String, pkg: String = "example", excluded: Set<String> = emptySet()) =
        scan(source, pkg, KotlinScan.items(source), excluded)

    @Test fun resolvesNullableLocalsWithinEachModule() {
        val host = NavigationHost()
        host.add(scope, "a")
        assertNull(host.wrap("Preview()"))
        host.add(visibility, "b")
        val wrapper = assertNotNull(host.wrap("Preview()"))
        assertContains(wrapper, "a.LocalTransition provides host, b.LocalVisibility provides this")
        assertContains(wrapper, "{ Preview() }")
        host.add(scope, "c")
        assertNull(host.wrap("Preview()"))
    }

    @Test fun skipUnrelatedPrivateAndPrunedBindings() {
        val host = NavigationHost()
        host.add(scope)
        host.add(visibility.replace("androidx.compose.animation", "other"))
        host.add(visibility.replace("internal", "private"))
        host.add(visibility, excluded = setOf("val LocalVisibility"))
        assertNull(host.wrap("Preview()"))
    }
}
