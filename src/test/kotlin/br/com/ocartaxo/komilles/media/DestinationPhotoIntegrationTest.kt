package br.com.ocartaxo.komilles.media

import br.com.ocartaxo.komilles.destination.DestinationFixture
import br.com.ocartaxo.komilles.destination.DestinationResponse
import br.com.ocartaxo.komilles.support.IntegrationTestSupport
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant

class DestinationPhotoIntegrationTest : IntegrationTestSupport() {
    @MockkBean
    private lateinit var photoStoragePort: PhotoStoragePort

    @Test
    fun `should presign register list and delete destination photo`() {
        val destinationId = createDestination()
        stubPhotoStorage()

        val presigned = requestPresignedPhoto(destinationId)
        assertTrue(presigned.objectKey.startsWith("destinations/$destinationId/"))

        val registered = registerUploadedPhoto(destinationId, presigned.objectKey)

        mockMvc.get("/api/v1/destinations/$destinationId/photos").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].id") { value(registered.id) }
            jsonPath("$[0].objectKey") { value(presigned.objectKey) }
        }

        mockMvc
            .delete("/api/v1/destinations/$destinationId/photos/${registered.id}") {
                with(writerJwt())
            }.andExpect {
                status { isNoContent() }
            }

        verify(exactly = 1) { photoStoragePort.deleteObject(presigned.objectKey) }

        mockMvc.get("/api/v1/destinations/$destinationId/photos").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(0) }
        }
    }

    @Test
    fun `should reject invalid contentType and oversized contentLength with 400 ProblemDetail`() {
        val destinationId = createDestination()

        mockMvc
            .post("/api/v1/destinations/$destinationId/photos/presign") {
                with(writerJwt())
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        PhotoPresignRequest(
                            contentType = "image/gif",
                            contentLength = VALID_PHOTO_SIZE_BYTES,
                        ),
                    )
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(HTTP_BAD_REQUEST) }
                jsonPath("$.fieldErrors.contentType") { exists() }
            }

        mockMvc
            .post("/api/v1/destinations/$destinationId/photos/presign") {
                with(writerJwt())
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        PhotoPresignRequest(
                            contentType = "image/png",
                            contentLength = OVERSIZED_PHOTO_BYTES,
                        ),
                    )
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(HTTP_BAD_REQUEST) }
            }
    }

    @Test
    fun `should enforce authorization on photo write endpoints`() {
        val destinationId = createDestination()
        val presignBody =
            objectMapper.writeValueAsString(
                PhotoPresignRequest(contentType = "image/webp", contentLength = VALID_PHOTO_SIZE_BYTES),
            )

        mockMvc
            .post("/api/v1/destinations/$destinationId/photos/presign") {
                contentType = MediaType.APPLICATION_JSON
                content = presignBody
            }.andExpect {
                status { isUnauthorized() }
            }

        mockMvc
            .post("/api/v1/destinations/$destinationId/photos/presign") {
                with(userJwt())
                contentType = MediaType.APPLICATION_JSON
                content = presignBody
            }.andExpect {
                status { isForbidden() }
            }
    }

    private fun stubPhotoStorage() {
        val keySlot = slot<String>()
        val expiresAt = Instant.parse("2026-06-01T12:15:00Z")
        every {
            photoStoragePort.generatePresignedUpload(
                objectKey = capture(keySlot),
                contentType = "image/jpeg",
                contentLength = VALID_PHOTO_SIZE_BYTES,
            )
        } answers {
            PresignedUpload(
                objectKey = keySlot.captured,
                uploadUrl = "http://localhost:9000/komilles-photos/${keySlot.captured}?sig=test",
                expiresAt = expiresAt,
                requiredHeaders = mapOf("Content-Type" to "image/jpeg"),
            )
        }
        every { photoStoragePort.deleteObject(any()) } just runs
    }

    private fun requestPresignedPhoto(destinationId: Long): PhotoPresignResponse {
        val result =
            mockMvc
                .post("/api/v1/destinations/$destinationId/photos/presign") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            PhotoPresignRequest(
                                contentType = "image/jpeg",
                                contentLength = VALID_PHOTO_SIZE_BYTES,
                            ),
                        )
                }.andExpect {
                    status { isOk() }
                    jsonPath("$.uploadUrl") { exists() }
                    jsonPath("$.requiredHeaders['Content-Type']") { value("image/jpeg") }
                }.andReturn()
        return objectMapper.readValue(result.response.contentAsString, PhotoPresignResponse::class.java)
    }

    private fun registerUploadedPhoto(destinationId: Long, objectKey: String): DestinationPhotoResponse {
        val result =
            mockMvc
                .post("/api/v1/destinations/$destinationId/photos") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            DestinationPhotoRegisterRequest(
                                objectKey = objectKey,
                                isCover = true,
                                displayOrder = 0,
                            ),
                        )
                }.andExpect {
                    status { isCreated() }
                    header { exists(HttpHeaders.LOCATION) }
                    jsonPath("$.objectKey") { value(objectKey) }
                    jsonPath("$.isCover") { value(true) }
                }.andReturn()
        return objectMapper.readValue(result.response.contentAsString, DestinationPhotoResponse::class.java)
    }

    private fun createDestination(): Long {
        val result =
            mockMvc
                .post("/api/v1/destinations") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content = objectMapper.writeValueAsString(DestinationFixture.createRequest())
                }.andExpect { status { isCreated() } }
                .andReturn()

        return objectMapper
            .readValue(result.response.contentAsString, DestinationResponse::class.java)
            .id
    }

    companion object {
        private const val VALID_PHOTO_SIZE_BYTES = 250_000L
        private const val OVERSIZED_PHOTO_BYTES = 10_000_000L
        private const val HTTP_BAD_REQUEST = 400
    }
}
