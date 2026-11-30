package br.com.ocartaxo.komilles.infra.security

import br.com.ocartaxo.komilles.infra.config.SecurityProperties
import br.com.ocartaxo.komilles.shared.domain.RateLimitExceededException
import com.fasterxml.jackson.databind.ObjectMapper
import io.github.oshai.kotlinlogging.KotlinLogging
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ProblemDetail
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.util.AntPathMatcher
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.HandlerExceptionResolver
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil

private val logger = KotlinLogging.logger {}

@Component
class RateLimitingFilter internal constructor(
    private val securityProperties: SecurityProperties,
    private val handlerExceptionResolver: HandlerExceptionResolver,
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
) : OncePerRequestFilter() {
    @Autowired
    constructor(
        securityProperties: SecurityProperties,
        @Qualifier("handlerExceptionResolver")
        handlerExceptionResolver: HandlerExceptionResolver,
        objectMapper: ObjectMapper,
    ) : this(securityProperties, handlerExceptionResolver, objectMapper, Clock.systemUTC())

    private val pathMatcher = AntPathMatcher()
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        if (!securityProperties.rateLimit.enabled) {
            return true
        }
        return request.method !in MUTABLE_HTTP_METHODS
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val routePattern = matchProtectedRoute(request)
        if (routePattern == null) {
            filterChain.doFilter(request, response)
            return
        }

        val clientKey = resolveClientKey(request)
        val bucketKey = "$clientKey|$routePattern"
        val retryAfterSeconds = tryAcquireOrGetRetryAfterSeconds(bucketKey)

        if (retryAfterSeconds == null) {
            filterChain.doFilter(request, response)
            return
        }

        logger.warn {
            "Rate limit exceeded for client='$clientKey' route='$routePattern' retryAfter=${retryAfterSeconds}s"
        }
        rejectRateLimited(request, response, retryAfterSeconds)
    }

    fun clearBuckets() {
        buckets.clear()
    }

    private fun tryAcquireOrGetRetryAfterSeconds(bucketKey: String): Long? {
        val nowMillis = clock.millis()
        val windowMillis = securityProperties.rateLimit.windowDuration.toMillis().coerceAtLeast(MIN_WINDOW_MILLIS)
        val maxRequests = securityProperties.rateLimit.maxRequestsPerWindow

        if (buckets.size > MAX_TRACKED_BUCKETS) {
            evictExpiredBuckets(nowMillis, windowMillis)
        }

        val retryAfterRef = AtomicReference<Long?>(null)
        buckets.compute(bucketKey) { _, existing ->
            val deque = existing ?: ArrayDeque()
            while (deque.isNotEmpty() && nowMillis - deque.first() >= windowMillis) {
                deque.removeFirst()
            }
            if (deque.size < maxRequests) {
                deque.addLast(nowMillis)
                retryAfterRef.set(null)
            } else {
                val oldestMillis = deque.first()
                val remainingMillis = (oldestMillis + windowMillis) - nowMillis
                val retrySeconds =
                    ceil(remainingMillis / MILLIS_PER_SECOND)
                        .toLong()
                        .coerceAtLeast(MIN_RETRY_AFTER_SECONDS)
                retryAfterRef.set(retrySeconds)
            }
            deque
        }
        return retryAfterRef.get()
    }

    private fun evictExpiredBuckets(nowMillis: Long, windowMillis: Long) {
        buckets.keys.forEach { key ->
            buckets.computeIfPresent(key) { _, deque ->
                while (deque.isNotEmpty() && nowMillis - deque.first() >= windowMillis) {
                    deque.removeFirst()
                }
                deque.ifEmpty { null }
            }
        }
    }

    private fun matchProtectedRoute(request: HttpServletRequest): String? {
        val method = request.method
        val path = request.requestURI
        return PROTECTED_ROUTES
            .firstOrNull { route ->
                route.method == method && pathMatcher.match(route.pattern, path)
            }?.let { "${it.method}:${it.pattern}" }
    }

    private fun resolveClientKey(request: HttpServletRequest): String {
        val authenticatedPrincipal =
            SecurityContextHolder
                .getContext()
                .authentication
                ?.takeIf { it.isAuthenticatedPrincipal() }
                ?.name
        if (authenticatedPrincipal != null) {
            return "user:$authenticatedPrincipal"
        }
        val remoteIp = request.remoteAddr?.takeIf { it.isNotBlank() } ?: "unknown"
        return "ip:$remoteIp"
    }

    private fun Authentication.isAuthenticatedPrincipal(): Boolean =
        isAuthenticated && this !is AnonymousAuthenticationToken && name.isNotBlank()

    private fun rejectRateLimited(
        request: HttpServletRequest,
        response: HttpServletResponse,
        retryAfterSeconds: Long,
    ) {
        val exception = RateLimitExceededException(retryAfterSeconds)
        val resolved = handlerExceptionResolver.resolveException(request, response, null, exception)
        if (resolved == null && !response.isCommitted) {
            val problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, exception.message).apply {
                    title = "Too Many Requests"
                    type = URI.create("https://komilles.ocartaxo.com.br/problems/rate-limit-exceeded")
                    instance = URI.create(request.requestURI)
                    setProperty("timestamp", Instant.now(clock).toString())
                    setProperty("retryAfterSeconds", retryAfterSeconds)
                }
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.setHeader(HttpHeaders.RETRY_AFTER, retryAfterSeconds.toString())
            response.contentType = MediaType.APPLICATION_PROBLEM_JSON_VALUE
            response.characterEncoding = StandardCharsets.UTF_8.name()
            objectMapper.writeValue(response.outputStream, problem)
        }
    }

    private data class RouteMatcher(val method: String, val pattern: String)

    companion object {
        private const val MILLIS_PER_SECOND = 1000.0
        private const val MIN_RETRY_AFTER_SECONDS = 1L
        private const val MIN_WINDOW_MILLIS = 1L
        private const val MAX_TRACKED_BUCKETS = 10_000

        private val MUTABLE_HTTP_METHODS =
            setOf(
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
            )

        private val PROTECTED_ROUTES =
            listOf(
                RouteMatcher(HttpMethod.POST.name(), "/api/v1/destinations"),
                RouteMatcher(HttpMethod.PUT.name(), "/api/v1/destinations/*"),
                RouteMatcher(HttpMethod.PATCH.name(), "/api/v1/destinations/*"),
                RouteMatcher(HttpMethod.DELETE.name(), "/api/v1/destinations/*"),
                RouteMatcher(HttpMethod.POST.name(), "/api/v1/destinations/*/photos/presign"),
                RouteMatcher(HttpMethod.POST.name(), "/api/v1/destinations/*/photos"),
                RouteMatcher(HttpMethod.DELETE.name(), "/api/v1/destinations/*/photos/*"),
                RouteMatcher(HttpMethod.POST.name(), "/api/v1/destinations/*/reviews"),
                RouteMatcher(HttpMethod.PATCH.name(), "/api/v1/reviews/*"),
                RouteMatcher(HttpMethod.DELETE.name(), "/api/v1/reviews/*"),
            )
    }
}
