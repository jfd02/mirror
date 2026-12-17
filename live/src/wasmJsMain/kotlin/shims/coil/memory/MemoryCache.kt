// Adapted from Coil 2.7.0's MemoryCache.Key.
package coil.memory

import coil3.memory.MemoryCache as PlatformMemoryCache

interface MemoryCache {
    data class Key(val key: String, val extras: Map<String, String> = emptyMap()) {
        internal fun asPlatformKey(): PlatformMemoryCache.Key = PlatformMemoryCache.Key(key, extras)
    }
}
