package androidx.datastore.core

import java.io.InputStream
import java.io.OutputStream

interface Serializer<T> {
    val defaultValue: T
    suspend fun readFrom(input: InputStream): T
    suspend fun writeTo(t: T, output: OutputStream)
}
