package br.com.ocartaxo.komilles.infra.config

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties(prefix = "app.ai.openai")
data class OpenAiProperties(
    val apiKey: String = "",
    @field:NotBlank
    val baseUrl: String = "https://api.openai.com",
    @field:NotBlank
    val model: String = "gpt-4o-mini",
    @field:NotNull
    val connectTimeout: Duration = Duration.ofSeconds(DEFAULT_CONNECT_TIMEOUT_SECONDS),
    @field:NotNull
    val readTimeout: Duration = Duration.ofSeconds(DEFAULT_READ_TIMEOUT_SECONDS),
    val fallbackEnabled: Boolean = true,
) {
    companion object {
        private const val DEFAULT_CONNECT_TIMEOUT_SECONDS = 3L
        private const val DEFAULT_READ_TIMEOUT_SECONDS = 10L
    }
}
