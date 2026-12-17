package mirror.compat

/** Preserves JVM variance annotations in declarations compiled for the browser. */
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.TYPE,
)
@Retention(AnnotationRetention.BINARY)
annotation class JvmSuppressWildcards(val suppress: Boolean = true)
