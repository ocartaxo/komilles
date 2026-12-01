package br.com.ocartaxo.komilles.infra.security

import br.com.ocartaxo.komilles.infra.config.SecurityProperties
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtDecoders
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant
import javax.crypto.spec.SecretKeySpec

@Configuration
@EnableWebSecurity
class SecurityConfig {
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        corsConfigurationSource: CorsConfigurationSource,
        rateLimitingFilter: RateLimitingFilter,
        objectMapper: ObjectMapper,
    ): SecurityFilterChain {
        val entryPoint = problemAuthenticationEntryPoint(objectMapper)
        val accessDenied = problemAccessDeniedHandler(objectMapper)

        return http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers(HttpMethod.GET, "/api/v1/destinations/**", "/api/v1/reviews/**")
                    .permitAll()
                    .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
                    .permitAll()
                    .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/destinations/*/reviews", "/api/v1/reviews/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/destinations/*/reviews", "/api/v1/reviews/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/destinations/*/reviews", "/api/v1/reviews/**")
                    .authenticated()
                    .requestMatchers(HttpMethod.POST, "/api/v1/destinations/**")
                    .hasAnyAuthority(SCOPE_DESTINATIONS_WRITE, ROLE_ADMIN)
                    .requestMatchers(HttpMethod.PUT, "/api/v1/destinations/**")
                    .hasAnyAuthority(SCOPE_DESTINATIONS_WRITE, ROLE_ADMIN)
                    .requestMatchers(HttpMethod.PATCH, "/api/v1/destinations/**")
                    .hasAnyAuthority(SCOPE_DESTINATIONS_WRITE, ROLE_ADMIN)
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/destinations/**")
                    .hasAnyAuthority(SCOPE_DESTINATIONS_WRITE, ROLE_ADMIN)
                    .anyRequest()
                    .authenticated()
            }.oauth2ResourceServer { oauth2 ->
                oauth2
                    .jwt(Customizer.withDefaults())
                    .authenticationEntryPoint(entryPoint)
                    .accessDeniedHandler(accessDenied)
            }.exceptionHandling { exceptions ->
                exceptions
                    .authenticationEntryPoint(entryPoint)
                    .accessDeniedHandler(accessDenied)
            }.addFilterAfter(rateLimitingFilter, BearerTokenAuthenticationFilter::class.java)
            .build()
    }

    @Bean
    fun corsConfigurationSource(securityProperties: SecurityProperties): CorsConfigurationSource {
        val configuration =
            CorsConfiguration().apply {
                allowedOrigins = securityProperties.cors.allowedOrigins
                allowedMethods = ALLOWED_HTTP_METHODS
                allowedHeaders = ALLOWED_HEADERS
                exposedHeaders = EXPOSED_HEADERS
            }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", configuration)
        }
    }

    @Bean
    fun jwtDecoder(securityProperties: SecurityProperties): JwtDecoder {
        val issuerUri = securityProperties.jwt.issuerUri.trim()
        val hmacSecret = securityProperties.jwt.hmacSecret.trim()

        return when {
            issuerUri.isNotEmpty() -> JwtDecoders.fromIssuerLocation(issuerUri)
            hmacSecret.isNotEmpty() -> buildHmacJwtDecoder(hmacSecret)
            else -> throw IllegalStateException(
                "JWT decoder configuration is missing: configure either " +
                    "'app.security.jwt.issuer-uri' or 'app.security.jwt.hmac-secret'.",
            )
        }
    }

    private fun buildHmacJwtDecoder(hmacSecret: String): JwtDecoder {
        val secretBytes = hmacSecret.toByteArray(StandardCharsets.UTF_8)
        require(secretBytes.size >= MIN_HS256_SECRET_BYTES) {
            "Property 'app.security.jwt.hmac-secret' must have at least " +
                "$MIN_HS256_SECRET_BYTES bytes for HS256."
        }
        val secretKey = SecretKeySpec(secretBytes, HMAC_SHA256_ALGORITHM)
        return NimbusJwtDecoder
            .withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build()
    }

    private fun problemAuthenticationEntryPoint(objectMapper: ObjectMapper): AuthenticationEntryPoint {
        val bearerDelegate = BearerTokenAuthenticationEntryPoint()
        return AuthenticationEntryPoint { request, response, authException ->
            bearerDelegate.commence(request, response, authException)
            writeSecurityProblem(
                request = request,
                response = response,
                objectMapper = objectMapper,
                status = HttpStatus.UNAUTHORIZED,
                title = "Unauthorized",
                detail = "Authentication is required to access this resource.",
                code = "unauthorized",
            )
        }
    }

    private fun problemAccessDeniedHandler(objectMapper: ObjectMapper): AccessDeniedHandler {
        val bearerDelegate = BearerTokenAccessDeniedHandler()
        return AccessDeniedHandler { request, response, accessDeniedException ->
            bearerDelegate.handle(request, response, accessDeniedException)
            writeSecurityProblem(
                request = request,
                response = response,
                objectMapper = objectMapper,
                status = HttpStatus.FORBIDDEN,
                title = "Forbidden",
                detail = "Insufficient permissions to perform this operation.",
                code = "forbidden",
            )
        }
    }

    @Suppress("LongParameterList")
    private fun writeSecurityProblem(
        request: HttpServletRequest,
        response: HttpServletResponse,
        objectMapper: ObjectMapper,
        status: HttpStatus,
        title: String,
        detail: String,
        code: String,
    ) {
        if (response.isCommitted) {
            return
        }
        val problem =
            ProblemDetail.forStatusAndDetail(status, detail).apply {
                this.title = title
                this.type = URI.create("https://komilles.ocartaxo.com.br/problems/$code")
                this.instance = URI.create(request.requestURI)
                setProperty("timestamp", Instant.now().toString())
            }
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
        response.characterEncoding = StandardCharsets.UTF_8.name()
        objectMapper.writeValue(response.outputStream, problem)
    }

    companion object {
        const val SCOPE_DESTINATIONS_WRITE = "SCOPE_destinations:write"
        const val ROLE_ADMIN = "ROLE_ADMIN"
        private const val HMAC_SHA256_ALGORITHM = "HmacSHA256"
        private const val MIN_HS256_SECRET_BYTES = 32
        private val ALLOWED_HTTP_METHODS = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        private val ALLOWED_HEADERS = listOf(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE)
        private val EXPOSED_HEADERS = listOf(HttpHeaders.LOCATION, HttpHeaders.RETRY_AFTER)
    }
}
