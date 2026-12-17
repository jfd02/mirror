// Translated from frameworks/base/core/java/android/util/AttributeSet.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.util

/**
 * The attributes of one XML tag. Previews have no inflated layout XML, so the browser never makes one; app code
 * still names the type, and passes null where the framework accepts it.
 */
interface AttributeSet {
    fun getAttributeCount(): Int
    fun getAttributeNamespace(index: Int): String? = null
    fun getAttributeName(index: Int): String
    fun getAttributeValue(index: Int): String?
    fun getAttributeValue(namespace: String?, name: String): String?
    fun getPositionDescription(): String
    fun getAttributeNameResource(index: Int): Int
    fun getAttributeListValue(namespace: String?, attribute: String, options: Array<String>, defaultValue: Int): Int
    fun getAttributeBooleanValue(namespace: String?, attribute: String, defaultValue: Boolean): Boolean
    fun getAttributeResourceValue(namespace: String?, attribute: String, defaultValue: Int): Int
    fun getAttributeIntValue(namespace: String?, attribute: String, defaultValue: Int): Int
    fun getAttributeUnsignedIntValue(namespace: String?, attribute: String, defaultValue: Int): Int
    fun getAttributeFloatValue(namespace: String?, attribute: String, defaultValue: Float): Float
    fun getAttributeListValue(index: Int, options: Array<String>, defaultValue: Int): Int
    fun getAttributeBooleanValue(index: Int, defaultValue: Boolean): Boolean
    fun getAttributeResourceValue(index: Int, defaultValue: Int): Int
    fun getAttributeIntValue(index: Int, defaultValue: Int): Int
    fun getAttributeUnsignedIntValue(index: Int, defaultValue: Int): Int
    fun getAttributeFloatValue(index: Int, defaultValue: Float): Float
    fun getIdAttribute(): String?
    fun getClassAttribute(): String?
    fun getIdAttributeResourceValue(defaultValue: Int): Int
    fun getStyleAttribute(): Int
}
