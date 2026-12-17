/*
 * Copyright 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package java.lang.ref

import kotlin.js.JsAny
import kotlin.js.JsReference
import kotlin.js.toJsReference
import kotlin.js.unsafeCast

/** AndroidX's Wasm weak-reference bridge with the Java accessors. */
@Suppress("OPT_IN_USAGE")
open class WeakReference<T : Any>(referent: T?) {
    private var delegate: WeakRef? = referent?.let { WeakRef(it.toJsReference()) }

    open fun get(): T? = delegate?.deref()?.unsafeCast<JsReference<T>>()?.get()
    open fun clear() { delegate = null }
    fun refersTo(reference: T?): Boolean = get() === reference
}

@Suppress("OPT_IN_USAGE")
private external class WeakRef(target: JsAny) : JsAny {
    fun deref(): JsAny?
}
