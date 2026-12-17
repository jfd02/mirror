package kotlinx.serialization.json

import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy

fun <T> Json.decodeFromStream(deserializer: DeserializationStrategy<T>, stream: InputStream): T =
    decodeFromString(deserializer, stream.readAllBytes().decodeToString(throwOnInvalidSequence = true))

fun <T> Json.encodeToStream(serializer: SerializationStrategy<T>, value: T, stream: OutputStream) =
    stream.write(encodeToString(serializer, value).encodeToByteArray())
