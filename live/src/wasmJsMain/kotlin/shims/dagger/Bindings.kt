package dagger

import kotlin.reflect.KClass

annotation class Module(val includes: Array<KClass<*>> = [], val subcomponents: Array<KClass<*>> = [])
annotation class Binds
annotation class Provides
annotation class BindsInstance

fun interface Lazy<T> {
    fun get(): T
}
