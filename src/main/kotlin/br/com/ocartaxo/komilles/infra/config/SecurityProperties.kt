package br.com.ocartaxo.komilles.infra.config

import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties(prefix = "app.security")
data class SecurityProperties(
    @field:Valid
    val cors: CorsProperties = CorsProperties(),
    @field:Valid
    val jwt: JwtProperties = JwtProperties(),
    @field:Valid
    val rateLimit: RateLimitProperties = RateLimitProperties(),
) {
    data class CorsProperties(
        val allowedOrigins: List<String> = listOf("http://localhost:3000", "http://localhost:5173"),
    )

    data class JwtProperties(
        val hmacSecret: String = "",
        val issuerUri: String = "",
    )

    data class RateLimitProperties(
        val enabled: Boolean = true,
        @field:Positive
        val maxRequestsPerWindow: Int = DEFAULT_MAX_REQUESTS_PER_WINDOW,
        @field:NotNull
        val windowDuration: Duration = Duration.ofMinutes(1),
    )

    companion object {
        private const val DEFAULT_MAX_REQUESTS_PER_WINDOW = 10
    }
}
