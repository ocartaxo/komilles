package br.com.ocartaxo.komilles.support

import br.com.ocartaxo.komilles.infra.security.RateLimitingFilter
import br.com.ocartaxo.komilles.infra.security.SecurityConfig
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

@Suppress("UnnecessaryAbstractClass")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class IntegrationTestSupport {
    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var objectMapper: ObjectMapper

    @Autowired
    protected lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var rateLimitingFilter: RateLimitingFilter

    @BeforeEach
    fun resetTestState() {
        jdbcTemplate.execute("TRUNCATE TABLE destination_photos, reviews, destinations RESTART IDENTITY CASCADE")
        rateLimitingFilter.clearBuckets()
    }

    protected fun writerJwt(subject: String = DEFAULT_WRITER_SUBJECT): JwtRequestPostProcessor = jwt()
        .jwt { token ->
            token
                .subject(subject)
                .claim("scope", "destinations:write")
        }.authorities(SimpleGrantedAuthority(SecurityConfig.SCOPE_DESTINATIONS_WRITE))

    protected fun adminJwt(subject: String = DEFAULT_ADMIN_SUBJECT): JwtRequestPostProcessor = jwt()
        .jwt { token -> token.subject(subject) }
        .authorities(SimpleGrantedAuthority(SecurityConfig.ROLE_ADMIN))

    protected fun userJwt(subject: String = DEFAULT_USER_SUBJECT): JwtRequestPostProcessor = jwt()
        .jwt { token ->
            token
                .subject(subject)
                .claim("scope", "reviews:write")
        }.authorities(SimpleGrantedAuthority(SCOPE_REVIEWS_WRITE))

    companion object {
        private const val POSTGRES_IMAGE = "postgres:16-alpine"
        private const val DEFAULT_WRITER_SUBJECT = "writer-user"
        private const val DEFAULT_ADMIN_SUBJECT = "admin-user"
        private const val DEFAULT_USER_SUBJECT = "regular-user"
        private const val SCOPE_REVIEWS_WRITE = "SCOPE_reviews:write"

        @JvmField
        @ServiceConnection
        val postgresContainer: PostgreSQLContainer<*> =
            PostgreSQLContainer(DockerImageName.parse(POSTGRES_IMAGE)).apply {
                start()
            }
    }
}
