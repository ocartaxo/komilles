package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.DestinationFixture
import br.com.ocartaxo.komilles.destination.DestinationResponse
import br.com.ocartaxo.komilles.support.IntegrationTestSupport
import org.hamcrest.Matchers.endsWith
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post

class ReviewIntegrationTest : IntegrationTestSupport() {
    @Test
    fun `should execute full review lifecycle with authenticated regular user`() {
        val destinationId = createDestination()
        val createResult =
            createReview(
                destinationId = destinationId,
                request =
                ReviewFixture.createRequest(
                    authorName = "Marina Silva",
                    comment = "Amazing wildlife and pristine waters!",
                    rating = 5,
                ),
            )

        val created = objectMapper.readValue(createResult.response.contentAsString, ReviewResponse::class.java)
        val locationHeader = createResult.response.getHeader(HttpHeaders.LOCATION).orEmpty()
        assertTrue(locationHeader.endsWith("/api/v1/reviews/${created.id}"))

        verifyListedAndSingleReview(destinationId, created.id)
        patchAndVerifyReview(created.id)

        mockMvc.delete("/api/v1/reviews/${created.id}") { with(userJwt()) }.andExpect {
            status { isNoContent() }
        }

        mockMvc.get("/api/v1/reviews/${created.id}").andExpect {
            status { isNotFound() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.status") { value(HTTP_NOT_FOUND) }
        }
    }

    @Test
    fun `should return 404 ProblemDetail when destination does not exist`() {
        val missingDestinationId = 9999L

        mockMvc
            .post("/api/v1/destinations/$missingDestinationId/reviews") {
                with(userJwt())
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(ReviewFixture.createRequest())
            }.andExpect {
                status { isNotFound() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(HTTP_NOT_FOUND) }
                jsonPath("$.type") { value(endsWith("/problems/resource-not-found")) }
            }
    }

    @Test
    fun `should validate rating bounds between 1 and 5`() {
        val destinationId = createDestination()

        listOf(0, OUT_OF_RANGE_HIGH_RATING).forEach { invalidRating ->
            mockMvc
                .post("/api/v1/destinations/$destinationId/reviews") {
                    with(userJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            ReviewFixture.createRequest(rating = invalidRating),
                        )
                }.andExpect {
                    status { isBadRequest() }
                    content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                    jsonPath("$.status") { value(HTTP_BAD_REQUEST) }
                    jsonPath("$.fieldErrors.rating") { exists() }
                }
        }
    }

    @Test
    fun `should return 401 when creating patching or deleting review without JWT`() {
        val destinationId = createDestination()
        val body = objectMapper.writeValueAsString(ReviewFixture.createRequest())

        mockMvc
            .post("/api/v1/destinations/$destinationId/reviews") {
                contentType = MediaType.APPLICATION_JSON
                content = body
            }.andExpect {
                status { isUnauthorized() }
            }

        mockMvc
            .patch("/api/v1/reviews/1") {
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(ReviewFixture.patchRequest(comment = "Blocked"))
            }.andExpect {
                status { isUnauthorized() }
            }

        mockMvc
            .delete("/api/v1/reviews/1")
            .andExpect {
                status { isUnauthorized() }
            }
    }

    private fun createReview(destinationId: Long, request: ReviewCreateRequest): MvcResult = mockMvc
        .post("/api/v1/destinations/$destinationId/reviews") {
            with(userJwt())
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            header { exists(HttpHeaders.LOCATION) }
            jsonPath("$.destinationId") { value(destinationId) }
        }.andReturn()

    private fun verifyListedAndSingleReview(destinationId: Long, reviewId: Long) {
        mockMvc.get("/api/v1/destinations/$destinationId/reviews").andExpect {
            status { isOk() }
            jsonPath("$.content.length()") { value(1) }
            jsonPath("$.content[0].id") { value(reviewId) }
            jsonPath("$.page.totalElements") { value(1) }
        }
        mockMvc.get("/api/v1/reviews/$reviewId").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(reviewId) }
            jsonPath("$.comment") { value("Amazing wildlife and pristine waters!") }
        }
    }

    private fun patchAndVerifyReview(reviewId: Long) {
        val updatedRating = 4
        mockMvc
            .patch("/api/v1/reviews/$reviewId") {
                with(userJwt())
                contentType = MediaType.APPLICATION_JSON
                content =
                    objectMapper.writeValueAsString(
                        ReviewFixture.patchRequest(
                            comment = "Great trip overall, slightly windy in August.",
                            rating = updatedRating,
                        ),
                    )
            }.andExpect {
                status { isOk() }
                jsonPath("$.authorName") { value("Marina Silva") }
                jsonPath("$.comment") { value("Great trip overall, slightly windy in August.") }
                jsonPath("$.rating") { value(updatedRating) }
            }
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
        private const val HTTP_BAD_REQUEST = 400
        private const val HTTP_NOT_FOUND = 404
        private const val OUT_OF_RANGE_HIGH_RATING = 6
    }
}
