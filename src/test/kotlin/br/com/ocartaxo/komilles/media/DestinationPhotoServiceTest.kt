package br.com.ocartaxo.komilles.media

import br.com.ocartaxo.komilles.destination.Destination
import br.com.ocartaxo.komilles.destination.DestinationFixture
import br.com.ocartaxo.komilles.destination.DestinationPhotoRepository
import br.com.ocartaxo.komilles.destination.DestinationRepository
import br.com.ocartaxo.komilles.destination.DestinationService
import br.com.ocartaxo.komilles.shared.domain.DestinationPhotoNotFoundException
import br.com.ocartaxo.komilles.shared.domain.InvalidMediaException
import br.com.ocartaxo.komilles.shared.domain.StorageUnavailableException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Optional

class DestinationPhotoServiceTest {
    private lateinit var destinationService: DestinationService
    private lateinit var destinationRepository: DestinationRepository
    private lateinit var photoRepository: DestinationPhotoRepository
    private lateinit var photoStoragePort: PhotoStoragePort
    private lateinit var service: DestinationPhotoService

    @BeforeEach
    fun setUp() {
        destinationService = mockk()
        destinationRepository = mockk()
        photoRepository = mockk()
        photoStoragePort = mockk()
        service =
            DestinationPhotoService(
                destinationService = destinationService,
                destinationRepository = destinationRepository,
                photoRepository = photoRepository,
                photoStoragePort = photoStoragePort,
                storageProperties = DestinationFixture.storageProperties(maxFileSizeBytes = MAX_FILE_BYTES),
            )
    }

    @Test
    fun `should generate presigned upload URL for supported MIME types`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val keySlot = slot<String>()
        val expiresAt = Instant.parse("2026-01-10T12:15:00Z")

        every { destinationService.findEntityById(destinationId) } returns destination
        every {
            photoStoragePort.generatePresignedUpload(
                objectKey = capture(keySlot),
                contentType = "image/webp",
                contentLength = VALID_FILE_BYTES,
            )
        } answers {
            PresignedUpload(
                objectKey = keySlot.captured,
                uploadUrl = "https://s3.komilles.test/upload/${keySlot.captured}",
                expiresAt = expiresAt,
                requiredHeaders = mapOf("Content-Type" to "image/webp"),
            )
        }

        val response =
            service.presignUpload(
                destinationId = destinationId,
                request = PhotoPresignRequest(contentType = " IMAGE/WEBP ", contentLength = VALID_FILE_BYTES),
            )

        assertTrue(response.objectKey.startsWith("destinations/$destinationId/"))
        assertTrue(response.objectKey.endsWith(".webp"))
        assertEquals(expiresAt, response.expiresAt)
        assertEquals("image/webp", response.requiredHeaders["Content-Type"])
    }

    @Test
    fun `should reject unsupported MIME type with InvalidMediaException`() {
        assertThrows(InvalidMediaException::class.java) {
            service.presignUpload(
                destinationId = DestinationFixture.DEFAULT_ID,
                request = PhotoPresignRequest(contentType = "image/gif", contentLength = VALID_FILE_BYTES),
            )
        }
        verify(exactly = 0) { photoStoragePort.generatePresignedUpload(any(), any(), any()) }
    }

    @Test
    fun `should reject file size exceeding maximum limit or non-positive size`() {
        val oversizedBytes = MAX_FILE_BYTES + 1L
        assertThrows(InvalidMediaException::class.java) {
            service.presignUpload(
                destinationId = DestinationFixture.DEFAULT_ID,
                request = PhotoPresignRequest(contentType = "image/jpeg", contentLength = oversizedBytes),
            )
        }
        assertThrows(InvalidMediaException::class.java) {
            service.presignUpload(
                destinationId = DestinationFixture.DEFAULT_ID,
                request = PhotoPresignRequest(contentType = "image/png", contentLength = 0L),
            )
        }
        verify(exactly = 0) { photoStoragePort.generatePresignedUpload(any(), any(), any()) }
    }

    @Test
    fun `should register photo when objectKey matches destination prefix`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val objectKey = "destinations/$destinationId/sunset.jpg"

        every { destinationService.findEntityById(destinationId) } returns destination
        every { destinationRepository.saveAndFlush(destination) } answers {
            firstArg<Destination>().apply {
                photos.last().id = REGISTERED_PHOTO_ID
            }
        }

        val response =
            service.registerPhoto(
                destinationId = destinationId,
                request =
                DestinationPhotoRegisterRequest(
                    objectKey = "  $objectKey  ",
                    isCover = true,
                    displayOrder = 1,
                ),
            )

        assertEquals(REGISTERED_PHOTO_ID, response.id)
        assertEquals(destinationId, response.destinationId)
        assertEquals(objectKey, response.objectKey)
        assertEquals("${DestinationFixture.DEFAULT_PUBLIC_BASE_URL}/$objectKey", response.url)
        assertTrue(response.isCover)
        assertEquals(1, response.displayOrder)
    }

    @Test
    fun `should reject photo registration when objectKey has invalid prefix or path traversal`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        every { destinationService.findEntityById(destinationId) } returns destination

        val invalidKeys =
            listOf(
                "destinations/999/other-destination.jpg",
                "destinations/$destinationId/../secret.jpg",
                "destinations/$destinationId/nested/sub.jpg",
                "destinations/$destinationId/file with spaces.jpg",
                "destinations/$destinationId/",
            )

        invalidKeys.forEach { invalidKey ->
            assertThrows(InvalidMediaException::class.java) {
                service.registerPhoto(
                    destinationId = destinationId,
                    request = DestinationPhotoRegisterRequest(objectKey = invalidKey),
                )
            }
        }
        verify(exactly = 0) { destinationRepository.saveAndFlush(any()) }
    }

    @Test
    fun `should ensure single cover photo when registering new cover`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val firstCover =
            destination
                .addPhoto(
                    objectKey = "destinations/$destinationId/first.jpg",
                    isCover = true,
                    displayOrder = 0,
                ).apply { id = 1L }

        every { destinationService.findEntityById(destinationId) } returns destination
        every { destinationRepository.saveAndFlush(destination) } answers {
            firstArg<Destination>().apply {
                photos.last().id = 2L
            }
        }

        val secondCover =
            service.registerPhoto(
                destinationId = destinationId,
                request =
                DestinationPhotoRegisterRequest(
                    objectKey = "destinations/$destinationId/second.jpg",
                    isCover = true,
                    displayOrder = 1,
                ),
            )

        assertFalse(firstCover.isCover)
        assertTrue(secondCover.isCover)
        assertEquals(1, destination.photos.count { it.isCover })
    }

    @Test
    fun `should delete photo from repository and tolerate storage cleanup failure`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val photo =
            DestinationFixture.photoEntity(
                destination = destination,
                id = REGISTERED_PHOTO_ID,
                objectKey = "destinations/$destinationId/cleanup.jpg",
            )

        every { destinationService.findEntityById(destinationId) } returns destination
        every { photoRepository.findById(REGISTERED_PHOTO_ID) } returns Optional.of(photo)
        every { photoRepository.delete(photo) } just runs
        every { photoRepository.flush() } just runs
        every {
            photoStoragePort.deleteObject("destinations/$destinationId/cleanup.jpg")
        } throws StorageUnavailableException("S3 temporary error")

        service.deletePhoto(destinationId, REGISTERED_PHOTO_ID)

        verify(exactly = 1) { photoRepository.delete(photo) }
        verify(exactly = 1) { photoRepository.flush() }
        verify(exactly = 1) { photoStoragePort.deleteObject("destinations/$destinationId/cleanup.jpg") }
    }

    @Test
    fun `should throw DestinationPhotoNotFoundException when photo belongs to another destination`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val otherDestination = DestinationFixture.entity(id = 2L)
        val foreignPhoto = DestinationFixture.photoEntity(destination = otherDestination, id = REGISTERED_PHOTO_ID)

        every { destinationService.findEntityById(destinationId) } returns DestinationFixture.entity(id = destinationId)
        every { photoRepository.findById(REGISTERED_PHOTO_ID) } returns Optional.of(foreignPhoto)

        assertThrows(DestinationPhotoNotFoundException::class.java) {
            service.deletePhoto(destinationId, REGISTERED_PHOTO_ID)
        }
        verify(exactly = 0) { photoRepository.delete(any()) }
    }

    companion object {
        private const val MAX_FILE_BYTES = 1_048_576L
        private const val VALID_FILE_BYTES = 512_000L
        private const val REGISTERED_PHOTO_ID = 42L
    }
}
