package br.com.ocartaxo.komilles.infra.exception

import br.com.ocartaxo.komilles.shared.domain.DescriptionGenerationException
import br.com.ocartaxo.komilles.shared.domain.DestinationNotFoundException
import br.com.ocartaxo.komilles.shared.domain.DestinationPhotoNotFoundException
import br.com.ocartaxo.komilles.shared.domain.InvalidMediaException
import br.com.ocartaxo.komilles.shared.domain.RateLimitExceededException
import br.com.ocartaxo.komilles.shared.domain.ReviewNotFoundException
import br.com.ocartaxo.komilles.shared.domain.StorageUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import jakarta.persistence.OptimisticLockException
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.net.URI
import java.time.Instant

private val logger = KotlinLogging.logger {}

@RestControllerAdvice
class GlobalExceptionHandler {
    @ExceptionHandler(
        DestinationNotFoundException::class,
        ReviewNotFoundException::class,
        DestinationPhotoNotFoundException::class,
    )
    fun handleNotFound(
        ex: RuntimeException,
        request: HttpServletRequest,
    ): ProblemDetail =
        buildProblem(
            status = HttpStatus.NOT_FOUND,
            title = "Resource Not Found",
            detail = ex.message ?: "The requested resource was not found.",
            code = "resource-not-found",
            request = request,
        )

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(
        ex: NoResourceFoundException,
        request: HttpServletRequest,
    ): ProblemDetail =
        buildProblem(
            status = HttpStatus.NOT_FOUND,
            title = "Endpoint Not Found",
            detail = "No handler found for '${ex.resourcePath}'.",
            code = "endpoint-not-found",
            request = request,
        )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ProblemDetail {
        val fieldErrors =
            ex.bindingResult.fieldErrors.associate { error ->
                error.field to (error.defaultMessage ?: "Invalid value")
            }
        return buildProblem(
            status = HttpStatus.BAD_REQUEST,
            title = "Validation Error",
            detail = "One or more request fields failed validation.",
            code = "validation-error",
            request = request,
        ).apply {
            setProperty("fieldErrors", fieldErrors)
        }
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        ex: ConstraintViolationException,
        request: HttpServletRequest,
    ): ProblemDetail {
        val fieldErrors =
            ex.constraintViolations.associate { violation ->
                violation.propertyPath.toString().substringAfterLast('.') to violation.message
            }
        return buildProblem(
            status = HttpStatus.BAD_REQUEST,
            title = "Validation Error",
            detail = "One or more request parameters failed validation.",
            code = "validation-error",
            request = request,
        ).apply {
            setProperty("fieldErrors", fieldErrors)
        }
    }

    @ExceptionHandler(
        InvalidMediaException::class,
        IllegalArgumentException::class,
        HttpMessageNotReadableException::class,
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
    )
    fun handleBadRequest(
        ex: Exception,
        request: HttpServletRequest,
    ): ProblemDetail {
        val detail =
            when (ex) {
                is InvalidMediaException -> ex.message
                is IllegalArgumentException -> ex.message ?: "Invalid request argument."
                is MethodArgumentTypeMismatchException -> "Invalid value for parameter '${ex.name}'."
                is MissingServletRequestParameterException -> "Missing required parameter '${ex.parameterName}'."
                else -> "Malformed or unreadable JSON request payload."
            }
        return buildProblem(
            status = HttpStatus.BAD_REQUEST,
            title = "Bad Request",
            detail = detail,
            code = "bad-request",
            request = request,
        )
    }

    @ExceptionHandler(
        ObjectOptimisticLockingFailureException::class,
        OptimisticLockException::class,
        DataIntegrityViolationException::class,
    )
    fun handleConflict(
        ex: Exception,
        request: HttpServletRequest,
    ): ProblemDetail {
        logger.warn(ex) { "Conflict while processing ${request.method} ${request.requestURI}" }
        return buildProblem(
            status = HttpStatus.CONFLICT,
            title = "Resource Conflict",
            detail = "The resource was modified concurrently or violates a data integrity constraint.",
            code = "resource-conflict",
            request = request,
        )
    }

    @ExceptionHandler(RateLimitExceededException::class)
    fun handleRateLimit(
        ex: RateLimitExceededException,
        request: HttpServletRequest,
    ): ResponseEntity<ProblemDetail> {
        val problem =
            buildProblem(
                status = HttpStatus.TOO_MANY_REQUESTS,
                title = "Too Many Requests",
                detail = ex.message,
                code = "rate-limit-exceeded",
                request = request,
            ).apply {
                setProperty("retryAfterSeconds", ex.retryAfterSeconds)
            }
        return ResponseEntity
            .status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, ex.retryAfterSeconds.toString())
            .body(problem)
    }

    @ExceptionHandler(
        DescriptionGenerationException::class,
        StorageUnavailableException::class,
    )
    fun handleUpstreamUnavailable(
        ex: RuntimeException,
        request: HttpServletRequest,
    ): ProblemDetail {
        logger.error(ex) { "External provider failure on ${request.method} ${request.requestURI}" }
        return buildProblem(
            status = HttpStatus.SERVICE_UNAVAILABLE,
            title = "External Service Unavailable",
            detail = ex.message ?: "An upstream dependency is temporarily unavailable.",
            code = "service-unavailable",
            request = request,
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(
        ex: Exception,
        request: HttpServletRequest,
    ): ProblemDetail {
        logger.error(ex) { "Unhandled exception on ${request.method} ${request.requestURI}" }
        return buildProblem(
            status = HttpStatus.INTERNAL_SERVER_ERROR,
            title = "Internal Server Error",
            detail = "An unexpected internal error occurred.",
            code = "internal-server-error",
            request = request,
        )
    }

    private fun buildProblem(
        status: HttpStatus,
        title: String,
        detail: String,
        code: String,
        request: HttpServletRequest,
    ): ProblemDetail =
        ProblemDetail.forStatusAndDetail(status, detail).apply {
            this.title = title
            this.type = URI.create("https://komilles.ocartaxo.com.br/problems/$code")
            this.instance = URI.create(request.requestURI)
            setProperty("timestamp", Instant.now().toString())
        }
}
