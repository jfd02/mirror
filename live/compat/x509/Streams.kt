package mirror.compat

import java.io.ByteArrayInputStream

fun String.byteInputStream(): ByteArrayInputStream = ByteArrayInputStream(encodeToByteArray())
