package br.com.ocartaxo.komilles.infra.ai

import br.com.ocartaxo.komilles.destination.DestinationDescriptionGenerator
import br.com.ocartaxo.komilles.infra.config.OpenAiProperties
import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.github.tomakehurst.wiremock.stubbing.Scenario
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration
import org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.TestPropertySource
import java.time.Duration

@SpringBootTest(classes = [OpenAiDescriptionGeneratorWireMockTest.TestApplication::class])
@ActiveProfiles("test")
@TestPropertySource(
    properties = [
        "app.ai.openai.api-key=test-wiremock-openai-key",
        "app.ai.openai.model=gpt-4o-mini",
        "app.ai.openai.connect-timeout=1s",
        "app.ai.openai.read-timeout=600ms",
        "app.ai.openai.fallback-enabled=true",
        "resilience4j.retry.instances.openaiDescription.maxAttempts=3",
        "resilience4j.retry.instances.openaiDescription.waitDuration=20ms",
        "resilience4j.circuitbreaker.instances.openaiDescription.slidingWindowSize=2",
        "resilience4j.circuitbreaker.instances.openaiDescription.minimumNumberOfCalls=2",
        "resilience4j.circuitbreaker.instances.openaiDescription.failureRateThreshold=50",
    ],
)
class OpenAiDescriptionGeneratorWireMockTest {
    @Autowired
    private lateinit var descriptionGenerator: DestinationDescriptionGenerator

    @Autowired
    private lateinit var circuitBreakerRegistry: CircuitBreakerRegistry

    @BeforeEach
    fun resetWireMockAndCircuitBreaker() {
        wireMockServer.resetAll()
        circuitBreakerRegistry
            .circuitBreaker(OpenAiDescriptionGenerator.RESILIENCE_INSTANCE)
            .reset()
    }

    @Test
    fun `should return generated description on 200 OK and send expected contract headers and payload`() {
        val expectedText =
            "Kyoto enchants visitors with tranquil bamboo forests and historic shrines.\n\n" +
                "Savor traditional tea houses and seasonal gardens across old imperial districts."

        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .willReturn(
                    aResponse()
                        .withStatus(HttpStatus.OK.value())
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody(chatCompletionJson(expectedText)),
                ),
        )

        val result = descriptionGenerator.generate("Kyoto")

        assertEquals(expectedText, result)
        wireMockServer.verify(
            1,
            postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer test-wiremock-openai-key"))
                .withHeader(HttpHeaders.CONTENT_TYPE, equalTo(MediaType.APPLICATION_JSON_VALUE))
                .withRequestBody(matchingJsonPath("$.model", equalTo("gpt-4o-mini")))
                .withRequestBody(matchingJsonPath("$.messages[1].content", equalTo("Destination: Kyoto"))),
        )
    }

    @Test
    fun `should retry on 429 Too Many Requests and return description when subsequent attempt succeeds`() {
        val recoveredText = "Paris shines with riverside boulevards, art museums, and neighborhood bistros."

        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .inScenario("rate-limit-recovery")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(HttpStatus.TOO_MANY_REQUESTS.value()))
                .willSetStateTo("second-attempt"),
        )
        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .inScenario("rate-limit-recovery")
                .whenScenarioStateIs("second-attempt")
                .willReturn(aResponse().withStatus(HttpStatus.TOO_MANY_REQUESTS.value()))
                .willSetStateTo("third-attempt"),
        )
        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .inScenario("rate-limit-recovery")
                .whenScenarioStateIs("third-attempt")
                .willReturn(
                    aResponse()
                        .withStatus(HttpStatus.OK.value())
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody(chatCompletionJson(recoveredText)),
                ),
        )

        val result = descriptionGenerator.generate("Paris")

        assertEquals(recoveredText, result)
        wireMockServer.verify(EXPECTED_MAX_RETRY_ATTEMPTS, postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI)))
    }

    @Test
    fun `should retry on 500 Internal Server Error and return fallback description after exhausting attempts`() {
        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .willReturn(
                    aResponse()
                        .withStatus(HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("""{"error":{"message":"Upstream failure"}}"""),
                ),
        )

        val result = descriptionGenerator.generate("Rome")

        assertTrue(result.contains("Rome is a captivating travel destination"))
        wireMockServer.verify(EXPECTED_MAX_RETRY_ATTEMPTS, postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI)))
    }

    @Test
    fun `should retry on read timeout and return fallback description`() {
        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .willReturn(
                    aResponse()
                        .withFixedDelay(DELAY_EXCEEDING_READ_TIMEOUT_MS)
                        .withStatus(HttpStatus.OK.value())
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody(chatCompletionJson("Delayed response")),
                ),
        )

        val result = descriptionGenerator.generate("Reykjavik")

        assertTrue(result.contains("Reykjavik is a captivating travel destination"))
        await()
            .atMost(Duration.ofSeconds(VERIFY_TIMEOUT_SECONDS))
            .pollInterval(Duration.ofMillis(VERIFY_POLL_INTERVAL_MS))
            .untilAsserted {
                wireMockServer.verify(
                    EXPECTED_MAX_RETRY_ATTEMPTS,
                    postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI)),
                )
            }
    }

    @Test
    fun `should open circuit breaker after consecutive failures and short-circuit subsequent calls to fallback`() {
        wireMockServer.stubFor(
            post(urlEqualTo(CHAT_COMPLETIONS_URI))
                .willReturn(aResponse().withStatus(HttpStatus.INTERNAL_SERVER_ERROR.value())),
        )

        val circuitBreaker = circuitBreakerRegistry.circuitBreaker(OpenAiDescriptionGenerator.RESILIENCE_INSTANCE)
        assertEquals(CircuitBreaker.State.CLOSED, circuitBreaker.state)

        descriptionGenerator.generate("Lisbon")
        descriptionGenerator.generate("Porto")

        assertEquals(CircuitBreaker.State.OPEN, circuitBreaker.state)
        val callsBeforeShortCircuit = EXPECTED_CALLS_BEFORE_OPEN
        wireMockServer.verify(callsBeforeShortCircuit, postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI)))

        val shortCircuitedResult = descriptionGenerator.generate("Madeira")

        assertTrue(shortCircuitedResult.contains("Madeira is a captivating travel destination"))
        wireMockServer.verify(callsBeforeShortCircuit, postRequestedFor(urlEqualTo(CHAT_COMPLETIONS_URI)))
    }

    private fun chatCompletionJson(content: String): String {
        val escaped = content.replace("\n", "\\n")
        return """
            {
              "id": "chatcmpl-test-123",
              "choices": [
                {
                  "index": 0,
                  "message": {
                    "role": "assistant",
                    "content": "$escaped"
                  }
                }
              ]
            }
        """.trimIndent()
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(
        exclude = [
            DataSourceAutoConfiguration::class,
            HibernateJpaAutoConfiguration::class,
            FlywayAutoConfiguration::class,
            SecurityAutoConfiguration::class,
            OAuth2ResourceServerAutoConfiguration::class,
            ManagementWebSecurityAutoConfiguration::class,
        ],
    )
    @EnableConfigurationProperties(OpenAiProperties::class)
    @Import(OpenAiConfig::class, OpenAiDescriptionGenerator::class)
    class TestApplication

    companion object {
        private const val CHAT_COMPLETIONS_URI = "/v1/chat/completions"
        private const val EXPECTED_MAX_RETRY_ATTEMPTS = 3
        private const val EXPECTED_CALLS_BEFORE_OPEN = 6
        private const val DELAY_EXCEEDING_READ_TIMEOUT_MS = 950
        private const val VERIFY_TIMEOUT_SECONDS = 3L
        private const val VERIFY_POLL_INTERVAL_MS = 25L

        private val wireMockServer: WireMockServer =
            WireMockServer(wireMockConfig().dynamicPort()).apply {
                start()
            }

        @JvmStatic
        @DynamicPropertySource
        fun registerOpenAiBaseUrl(registry: DynamicPropertyRegistry) {
            registry.add("app.ai.openai.base-url") { wireMockServer.baseUrl() }
        }

        @JvmStatic
        @AfterAll
        fun stopWireMock() {
            wireMockServer.stop()
        }
    }
}
