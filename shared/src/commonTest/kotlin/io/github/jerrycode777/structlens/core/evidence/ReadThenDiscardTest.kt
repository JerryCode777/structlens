package io.github.jerrycode777.structlens.core.evidence

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The camera capture is a temporary file that still carries its location: it must always be removed. */
class ReadThenDiscardTest {
    @Test
    fun theTemporaryFileIsDiscardedAfterASuccessfulRead() =
        runTest {
            var discarded = 0

            val bytes = readThenDiscard(read = { byteArrayOf(1, 2) }, discard = { discarded++ })

            assertContentEquals(byteArrayOf(1, 2), bytes)
            assertEquals(1, discarded)
        }

    @Test
    fun theTemporaryFileIsDiscardedEvenWhenTheReadFails() =
        runTest {
            var discarded = 0

            val bytes = readThenDiscard<ByteArray>(read = { error("unreadable") }, discard = { discarded++ })

            assertNull(bytes)
            assertEquals(1, discarded)
        }

    @Test
    fun aFailingDiscardDoesNotCostTheOwnerAGoodPhoto() =
        runTest {
            val bytes = readThenDiscard(read = { byteArrayOf(7) }, discard = { error("already deleted") })

            assertContentEquals(byteArrayOf(7), bytes)
        }

    @Test
    fun theTemporaryFileIsDiscardedWhenTheReadIsCancelled() =
        runTest {
            var discarded = false
            val job =
                launch {
                    readThenDiscard<ByteArray>(
                        read = {
                            yield()
                            throw CancellationException("screen closed")
                        },
                        discard = {
                            yield()
                            discarded = true
                        },
                    )
                }
            yield()
            job.cancel()
            job.join()

            assertTrue(discarded)
        }
}
