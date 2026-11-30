package io.github.jerrycode777.structlens.core.evidence

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class ThumbnailLoaderTest {
    private val directory = Path(SystemTemporaryDirectory, "structlens-thumbs-${Random.nextLong().toULong()}")
    private val store = EvidencePhotoStore(directory)
    private val stored = TestImages.jpeg(TestImages.JFIF)

    @AfterTest
    fun cleanUp() =
        runTest {
            store.deleteAll("a")
            SystemFileSystem.delete(directory, mustExist = false)
        }

    private suspend fun photo(): Evidence =
        assertIs<PhotoImportResult.Imported>(store.import("a", ElementType.WALL, PickedPhoto(stored))).evidence

    @Test
    fun eachPhotoIsScaledOnceAndThenServedFromMemory() =
        runTest {
            var scaled = 0
            val small = byteArrayOf(9, 9, 9)
            val loader =
                ThumbnailLoader(
                    store,
                    shrink = {
                        scaled++
                        small
                    },
                )
            val evidence = photo()

            val first = loader.load(evidence)
            val second = loader.load(evidence)

            assertContentEquals(small, first)
            assertSame(first, second)
            assertEquals(1, scaled)
        }

    @Test
    fun aFormatThePlatformCannotScaleFallsBackToTheStoredPhoto() =
        runTest {
            val loader = ThumbnailLoader(store, shrink = { error("unsupported") })

            assertContentEquals(stored, loader.load(photo()))
        }

    @Test
    fun aMissingPhotoHasNoThumbnail() =
        runTest {
            val loader = ThumbnailLoader(store, shrink = { it })
            val evidence = photo()
            store.delete(evidence)

            assertNull(loader.load(evidence))
            assertNull(loader.load(Evidence("demo", ElementType.FACADE, "demo://facade")))
        }
}
