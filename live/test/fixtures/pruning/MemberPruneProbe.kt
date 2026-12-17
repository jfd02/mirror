package pruningprobe

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import java.util.zip.CRC32

object Constants {
    const val TITLE = "Still live"
    val SAMPLES = arrayOf(1, 2, 3)
    val CHECKSUM = CRC32().value
}

class Presenter {
    fun heading() = Constants.TITLE
    fun checksum() = CRC32().value
}

interface ChecksumProvider {
    fun checksum(): Long
}

object RequiredProvider : ChecksumProvider {
    const val LABEL = "An override shares this owner"
    override fun checksum() = CRC32().value
}

@Composable
@Preview
fun retainedPreview() {
    Text(Presenter().heading() + " " + Constants.SAMPLES.joinToString())
}

@Composable
@Preview
fun dependentPreview() {
    Text(Constants.CHECKSUM.toString())
}

@Composable
@Preview
fun overrideOwnerPreview() {
    Text(RequiredProvider.LABEL)
}
