package br.com.ocartaxo.komilles.infra.security

import br.com.ocartaxo.komilles.destination.DestinationFixture
import br.com.ocartaxo.komilles.destination.DestinationResponse
import br.com.ocartaxo.komilles.media.PhotoPresignRequest
import br.com.ocartaxo.komilles.media.PhotoStoragePort
import br.com.ocartaxo.komilles.media.PresignedUpload
import br.com.ocartaxo.komilles.support.IntegrationTestSupport
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant

@TestPropertySource(
    properties = [
        "app.security.rate-limit.enabled=true",
        "app.security.rate-limit.max-requests-per-window=2",
        "app.security.rate-limit.window-duration=1m",
    ],
)
class RateLimitingIntegrationTest : IntegrationTestSupport() {
    @MockkBean
    private lateinit var photoStoragePort: PhotoStoragePort

    @Test
    fun `should return 429 with Retry-After and ProblemDetail when destination limit exceeded`() {
        repeat(ALLOWED_REQUESTS_IN_WINDOW) { index ->
            mockMvc
                .post("/api/v1/destinations") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            DestinationFixture.createRequest(name = "Destination $index"),
                        )
                }.andExpect {
                    status { isCreated() }
                }
        }

        val throttledResult =
            mockMvc
                .post("/api/v1/destinations") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            DestinationFixture.createRequest(name = "Exceeded Destination"),
                        )
                }.andExpect {
                    status { isTooManyRequests() }
                    header { exists(HttpHeaders.RETRY_AFTER) }
                    content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                    jsonPath("$.status") { value(HTTP_TOO_MANY_REQUESTS) }
                    jsonPath("$.title") { value("Too Many Requests") }
                    jsonPath("$.type") { value(endsWith("/problems/rate-limit-exceeded")) }
                    jsonPath("$.retryAfterSeconds") { exists() }
                }.andReturn()

        val retryAfterHeader =
            throttledResult.response
                .getHeader(HttpHeaders.RETRY_AFTER)
                ?.toLongOrNull() ?: 0L
        assertTrue(retryAfterHeader >= 1L)

        mockMvc.get("/api/v1/destinations").andExpect {
            status { isOk() }
        }
    }

    @Test
    fun `should rate limit photo presign endpoint independently per client`() {
        val destinationId = createDestinationAsSetupWriter()
        stubPresignedUpload(destinationId)

        val presignBody =
            objectMapper.writeValueAsString(
                PhotoPresignRequest(contentType = "image/jpeg", contentLength = PRESIGN_CONTENT_LENGTH),
            )

        repeat(ALLOWED_REQUESTS_IN_WINDOW) {
            mockMvc
                .post("/api/v1/destinations/$destinationId/photos/presign") {
                    with(writerJwt("uploader-client"))
                    contentType = MediaType.APPLICATION_JSON
                    content = presignBody
                }.andExpect {
                    status { isOk() }
                }
        }

        mockMvc
            .post("/api/v1/destinations/$destinationId/photos/presign") {
                with(writerJwt("uploader-client"))
                contentType = MediaType.APPLICATION_JSON
                content = presignBody
            }.andExpect {
                status { isTooManyRequests() }
                header { exists(HttpHeaders.RETRY_AFTER) }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(HTTP_TOO_MANY_REQUESTS) }
            }
    }

    private fun createDestinationAsSetupWriter(): Long {
        val createResult =
            mockMvc
                .post("/api/v1/destinations") {
                    with(writerJwt("setup-writer"))
                    contentType = MediaType.APPLICATION_JSON
                    content = objectMapper.writeValueAsString(DestinationFixture.createRequest())
                }.andExpect { status { isCreated() } }
                .andReturn()

        return objectMapper
            .readValue(createResult.response.contentAsString, DestinationResponse::class.java)
            .id
    }

    private fun stubPresignedUpload(destinationId: Long) {
        every {
            photoStoragePort.generatePresignedUpload(any(), any(), any())
        } returns
            PresignedUpload(
                objectKey = "destinations/$destinationId/photo.jpg",
                uploadUrl = "http://localhost:9000/komilles-photos/destinations/$destinationId/photo.jpg",
                expiresAt = Instant.parse("2026-06-01T12:15:00Z"),
                requiredHeaders = mapOf("Content-Type" to "image/jpeg"),
            )
    }

    companion object {
        private const val ALLOWED_REQUESTS_IN_WINDOW = 2
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val PRESIGN_CONTENT_LENGTH = 128_000L
    }
}
