package mirror.compat

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

object Charsets {
    val UTF_8 get() = StandardCharsets.UTF_8
    val UTF_16 get() = StandardCharsets.UTF_16
    val UTF_16BE get() = StandardCharsets.UTF_16BE
    val UTF_16LE get() = StandardCharsets.UTF_16LE
    val US_ASCII get() = StandardCharsets.US_ASCII
    val ISO_8859_1 get() = StandardCharsets.ISO_8859_1
    val UTF_32 get() = Charset.forName("UTF-32")
    val UTF_32BE get() = Charset.forName("UTF-32BE")
    val UTF_32LE get() = Charset.forName("UTF-32LE")
}
