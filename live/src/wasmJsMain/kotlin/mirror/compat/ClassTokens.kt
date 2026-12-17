package mirror.compat

import kotlin.reflect.KClass

typealias Integer = java.lang.Integer

// Wasm can identify Kotlin classes and test instances without loading Java classes.
val <T : Any> KClass<T>.java: KClass<T> get() = this
val <T : Any> T.javaClass: KClass<out T> get() = this::class
val KClass<*>.name: String get() = qualifiedName ?: simpleName.orEmpty()
val Throwable.localizedMessage: String? get() = message
