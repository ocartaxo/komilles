package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.support.IntegrationTestSupport
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import io.mockk.verify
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
import org.springframework.test.web.servlet.put
import java.math.BigDecimal

class DestinationIntegrationTest : IntegrationTestSupport() {
    @MockkBean
    private lateinit var descriptionGenerator: DestinationDescriptionGenerator

    @Test
    fun `should execute full destination CRUD flow with Location header`() {
        val postResult =
            postDestination(
                DestinationFixture.createRequest(
                    name = "Fernando de Noronha",
                    price = BigDecimal("4250.00"),
                    meta = "Marine paradise",
                    description = "Volcanic islands with protected beaches.",
                ),
            )
        val created = readDestination(postResult)
        val locationHeader = postResult.response.getHeader(HttpHeaders.LOCATION).orEmpty()
        assertTrue(locationHeader.endsWith("$DESTINATIONS_BASE_PATH/${created.id}"))
        verify(exactly = 0) { descriptionGenerator.generate(any(), any()) }

        mockMvc.get("$DESTINATIONS_BASE_PATH/${created.id}").andExpect {
            status { isOk() }
            jsonPath("$.id") { value(created.id) }
            jsonPath("$.name") { value("Fernando de Noronha") }
        }

        replaceDestination(created.id)

        mockMvc.delete("$DESTINATIONS_BASE_PATH/${created.id}") { with(writerJwt()) }.andExpect {
            status { isNoContent() }
        }

        mockMvc.get("$DESTINATIONS_BASE_PATH/${created.id}").andExpect {
            status { isNotFound() }
            content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            jsonPath("$.status") { value(HTTP_NOT_FOUND) }
            jsonPath("$.title") { value("Resource Not Found") }
            jsonPath("$.type") { value(endsWith("/problems/resource-not-found")) }
        }
    }

    @Test
    fun `should generate AI description when omitted on create`() {
        val aiSummary = "Generated AI itinerary for Atacama Desert."
        every { descriptionGenerator.generate("Atacama") } returns aiSummary

        val request =
            DestinationFixture.createRequest(
                name = "Atacama",
                price = BigDecimal("3100.00"),
                description = null,
            )

        mockMvc
            .post(DESTINATIONS_BASE_PATH) {
                with(adminJwt())
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(request)
            }.andExpect {
                status { isCreated() }
                jsonPath("$.name") { value("Atacama") }
                jsonPath("$.description") { value(aiSummary) }
            }

        verify(exactly = 1) { descriptionGenerator.generate("Atacama") }
    }

    @Test
    fun `should filter destinations by name and paginate results`() {
        listOf("Praia do Rosa", "Praia do Forte", "Gramado").forEach { destinationName ->
            postDestination(DestinationFixture.createRequest(name = destinationName))
        }

        mockMvc
            .get(DESTINATIONS_BASE_PATH) {
                param("name", "praia")
                param("page", "0")
                param("size", "1")
            }.andExpect {
                status { isOk() }
                jsonPath("$.content.length()") { value(1) }
                jsonPath("$.page.totalElements") { value(2) }
                jsonPath("$.page.totalPages") { value(2) }
            }
    }

    @Test
    fun `should patch destination preserving omitted fields and updating updatedAt`() {
        val initial =
            readDestination(
                postDestination(
                    DestinationFixture.createRequest(
                        name = "Bariloche",
                        price = BigDecimal("2800.00"),
                        meta = "Andean lakes",
                        description = "Snow peaks and artisanal chocolate.",
                    ),
                ),
            )

        Thread.sleep(TIMESTAMP_TICK_MS)

        val patchResult =
            mockMvc
                .patch("$DESTINATIONS_BASE_PATH/${initial.id}") {
                    with(writerJwt())
                    contentType = MediaType.APPLICATION_JSON
                    content =
                        objectMapper.writeValueAsString(
                            DestinationFixture.patchRequest(name = "San Carlos de Bariloche"),
                        )
                }.andExpect {
                    status { isOk() }
                    jsonPath("$.name") { value("San Carlos de Bariloche") }
                    jsonPath("$.price") { value(2800.00) }
                    jsonPath("$.meta") { value("Andean lakes") }
                    jsonPath("$.description") { value("Snow peaks and artisanal chocolate.") }
                }.andReturn()

        val patched = readDestination(patchResult)
        assertTrue(patched.updatedAt.isAfter(initial.updatedAt))
    }

    @Test
    fun `should return 400 ProblemDetail with fieldErrors when payload is invalid`() {
        val invalidPayload = """{"name":"   ","price":-15.00}"""

        mockMvc
            .post(DESTINATIONS_BASE_PATH) {
                with(writerJwt())
                contentType = MediaType.APPLICATION_JSON
                content = invalidPayload
            }.andExpect {
                status { isBadRequest() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
                jsonPath("$.status") { value(HTTP_BAD_REQUEST) }
                jsonPath("$.title") { value("Validation Error") }
                jsonPath("$.fieldErrors.name") { exists() }
                jsonPath("$.fieldErrors.price") { exists() }
            }
    }

    @Test
    fun `should enforce 401 without JWT and 403 without destinations write authority`() {
        val validBody = objectMapper.writeValueAsString(DestinationFixture.createRequest())

        mockMvc
            .post(DESTINATIONS_BASE_PATH) {
                contentType = MediaType.APPLICATION_JSON
                content = validBody
            }.andExpect {
                status { isUnauthorized() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            }

        mockMvc
            .post(DESTINATIONS_BASE_PATH) {
                with(userJwt())
                contentType = MediaType.APPLICATION_JSON
                content = validBody
            }.andExpect {
                status { isForbidden() }
                content { contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON) }
            }
    }

    private fun postDestination(request: DestinationCreateRequest): MvcResult = mockMvc
        .post(DESTINATIONS_BASE_PATH) {
            with(writerJwt())
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(request)
        }.andExpect {
            status { isCreated() }
            header { exists(HttpHeaders.LOCATION) }
        }.andReturn()

    private fun replaceDestination(destinationId: Long) {
        val putRequest =
            DestinationFixture.putRequest(
                name = "Noronha Archipelago",
                price = BigDecimal("4599.90"),
                meta = "Updated marine sanctuary",
                description = "Updated description with diving trails.",
            )
        mockMvc
            .put("$DESTINATIONS_BASE_PATH/$destinationId") {
                with(writerJwt())
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(putRequest)
            }.andExpect {
                status { isOk() }
                jsonPath("$.name") { value("Noronha Archipelago") }
                jsonPath("$.price") { value(4599.90) }
                jsonPath("$.meta") { value("Updated marine sanctuary") }
            }
    }

    private fun readDestination(result: MvcResult): DestinationResponse =
        objectMapper.readValue(result.response.contentAsString, DestinationResponse::class.java)

    companion object {
        private const val DESTINATIONS_BASE_PATH = "/api/v1/destinations"
        private const val HTTP_BAD_REQUEST = 400
        private const val HTTP_NOT_FOUND = 404
        private const val TIMESTAMP_TICK_MS = 15L
    }
}
