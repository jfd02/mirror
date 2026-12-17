package dagger.hilt

import kotlin.reflect.KClass

annotation class EntryPoint
annotation class InstallIn(vararg val value: KClass<*>)

object EntryPoints {
    fun <T> get(component: Any, entryPoint: KClass<T>): T where T : Any =
        error("Hilt entry points require an Android dependency graph. Pass the preview dependency explicitly.")
}
