package dev.icerock.moko.resources.desc

import android.content.Context
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource

fun interface StringDesc {
    fun toString(context: Context): String

    companion object
}

fun StringDesc.Companion.Resource(resource: StringResource): StringDesc =
    StringDesc { it.getString(resource.resourceId) }

fun StringDesc.Companion.ResourceFormatted(resource: StringResource, vararg args: Any?): StringDesc =
    StringDesc { it.getString(resource.resourceId, *args) }

fun StringDesc.Companion.Plural(resource: PluralsResource, quantity: Int): StringDesc =
    StringDesc { it.resources.getQuantityString(resource.resourceId, quantity) }

fun StringDesc.Companion.PluralFormatted(resource: PluralsResource, quantity: Int, vararg args: Any?): StringDesc =
    StringDesc { it.resources.getQuantityString(resource.resourceId, quantity, *args) }
