package mirror.compat

// Kotlin/JVM's default import marks the generated method ACC_SYNCHRONIZED.
// Each Wasm preview runs on one JS thread, so there is no competing monitor owner.
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.PROPERTY_SETTER)
@Retention(AnnotationRetention.BINARY)
annotation class Synchronized
