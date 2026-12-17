package mirror.live

import mirror.render.PREVIEW_RANDOM_SEED
import kotlin.random.Random

/** Each frozen scene owns its stream, even when board recordings interleave. */
object PreviewRandom : Random() {
    private var delegate: Random = Random.Default

    internal fun stream(capturing: Boolean): Random =
        if (capturing) Random(PREVIEW_RANDOM_SEED) else Random.Default

    internal fun configure(capturing: Boolean) {
        delegate = stream(capturing)
    }

    internal fun <T> withStream(random: Random, block: () -> T): T {
        val previous = delegate
        delegate = random
        try {
            return block()
        } finally {
            delegate = previous
        }
    }

    override fun nextBits(bitCount: Int) = delegate.nextBits(bitCount)
    override fun nextInt() = delegate.nextInt()
    override fun nextInt(until: Int) = delegate.nextInt(until)
    override fun nextInt(from: Int, until: Int) = delegate.nextInt(from, until)
    override fun nextLong() = delegate.nextLong()
    override fun nextLong(until: Long) = delegate.nextLong(until)
    override fun nextLong(from: Long, until: Long) = delegate.nextLong(from, until)
    override fun nextBoolean() = delegate.nextBoolean()
    override fun nextDouble() = delegate.nextDouble()
    override fun nextDouble(until: Double) = delegate.nextDouble(until)
    override fun nextDouble(from: Double, until: Double) = delegate.nextDouble(from, until)
    override fun nextFloat() = delegate.nextFloat()
    override fun nextBytes(array: ByteArray, fromIndex: Int, toIndex: Int) = delegate.nextBytes(array, fromIndex, toIndex)
    override fun nextBytes(array: ByteArray) = delegate.nextBytes(array)
    override fun nextBytes(size: Int) = delegate.nextBytes(size)
}
