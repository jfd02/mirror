package dev.icerock.moko.resources

// The generated Android resource catalog identifies strings and plurals by their R ids.
data class StringResource(val resourceId: Int)
data class PluralsResource(val resourceId: Int)

// Android resource containers carry no additional platform metadata.
class ResourcePlatformDetails

interface ResourceContainer<T> {
    val __platformDetails: ResourcePlatformDetails
    fun values(): List<T>
}
