package androidx.navigation3.runtime.serialization

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.KSerializer
import kotlinx.serialization.PolymorphicSerializer

/** The browser can serialize keys when their concrete serializers are registered in the format's module. */
class NavKeySerializer : KSerializer<NavKey> by PolymorphicSerializer(NavKey::class)
