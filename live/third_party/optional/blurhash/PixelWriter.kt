// From Vanniktech BlurHash 0.3.0. See LICENSE.
// Copyright (c) 2022 Niklas Baudy
// SPDX-License-Identifier: MIT
package com.vanniktech.blurhash

/** Counterpart of [PixelReader]. */
internal interface PixelWriter<T : Any> {
  fun write(x: Int, y: Int, width: Int, red: Int, green: Int, blue: Int)

  fun get(): T
}
