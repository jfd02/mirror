package mirror.compat

import java.util.Optional

fun <T : Any> Optional<out T>.getOrDefault(defaultValue: T): T =
    if (isPresent) get() else defaultValue
