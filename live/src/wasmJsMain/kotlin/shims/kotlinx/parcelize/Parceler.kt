package kotlinx.parcelize

import android.os.Parcel
import android.os.Parcelable

interface Parceler<T> {
    fun create(parcel: Parcel): T
    fun T.write(parcel: Parcel, flags: Int)
    fun newArray(size: Int): Array<T> = throw NotImplementedError("Use the generated Parcelable.Creator")
}

inline fun <reified T : Parcelable> parcelableCreator(): Parcelable.Creator<T> = Parcel.creator(T::class)
