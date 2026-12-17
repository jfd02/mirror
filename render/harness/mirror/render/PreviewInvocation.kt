package mirror.render

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.reflect.asComposableMethod
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.reflect.KFunction

private val legacyComposer by lazy {
    Composer::class.java.methods.none { it.name == "startReplaceGroup" }
}

private val kotlinFunction by lazy {
    // The scanner carries the reflection implementation at runtime, even on lean test compile classpaths.
    Class.forName("kotlin.reflect.jvm.ReflectJvmMapping").getMethod("getKotlinFunction", Method::class.java)
}

internal fun previewContent(entry: Entry): @Composable () -> Unit {
    // Recreate provider data inside each capture's seeded random scope.
    val preview = entry.newPreview()
    if (!legacyComposer || preview.previewIndex != null) return { preview() }

    // The legacy scanner supplies null placeholders for default parameters. Primitive arguments need
    // Compose's own JVM invoker, which supplies placeholder values and the original default masks.
    val method = runCatching {
        Class.forName(preview.declaringClass, false, Entry::class.java.classLoader).declaredMethods.asSequence()
            .filter { it.name == preview.methodName && Modifier.isStatic(it.modifiers) }
            .filter { candidate ->
                val parameters = (kotlinFunction.invoke(null, candidate) as? KFunction<*>)?.parameters
                !parameters.isNullOrEmpty() && parameters.all { it.isOptional }
            }
            .mapNotNull { it.asComposableMethod() }
            .singleOrNull { candidate -> candidate.parameterTypes.any { it.isPrimitive } }
    }.getOrNull() ?: return { preview() }

    method.asMethod().isAccessible = true
    return { method.invoke(currentComposer, null) }
}
