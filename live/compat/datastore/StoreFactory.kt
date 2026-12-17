package mirror.compat

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.WebLocalStorage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.OutputStream
import okio.BufferedSink
import okio.BufferedSource

fun <T> DataStoreFactory.create(
    serializer: Serializer<T>,
    migrations: List<DataMigration<T>> = emptyList(),
    produceFile: () -> File,
): DataStore<T> {
    val adapted = object : OkioSerializer<T> {
        override val defaultValue: T get() = serializer.defaultValue

        override suspend fun readFrom(source: BufferedSource): T =
            serializer.readFrom(ByteArrayInputStream(source.readByteArray()))

        override suspend fun writeTo(t: T, sink: BufferedSink) =
            serializer.writeTo(t, object : OutputStream() {
                override fun write(value: Int) {
                    sink.writeByte(value)
                }

                override fun write(bytes: ByteArray) {
                    sink.write(bytes)
                }

                override fun write(bytes: ByteArray, offset: Int, length: Int) {
                    sink.write(bytes, offset, length)
                }
            })
    }
    return create(storage = WebLocalStorage(adapted, produceFile().path), migrations = migrations)
}
