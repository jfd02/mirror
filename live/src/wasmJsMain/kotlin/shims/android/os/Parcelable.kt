package android.os

interface Parcelable {
    fun describeContents(): Int = 0
    fun writeToParcel(dest: Parcel, flags: Int) {
        throw BadParcelableException("No parcel writer for ${this::class.qualifiedName}")
    }

    interface Creator<T> {
        fun createFromParcel(source: Parcel): T
        fun newArray(size: Int): Array<T?>
    }

    interface ClassLoaderCreator<T> : Creator<T> {
        fun createFromParcel(source: Parcel, loader: Any?): T
    }

    companion object {
        const val CONTENTS_FILE_DESCRIPTOR = 1
        const val PARCELABLE_WRITE_RETURN_VALUE = 1
        const val PARCELABLE_ELIDE_DUPLICATES = 2
    }
}
