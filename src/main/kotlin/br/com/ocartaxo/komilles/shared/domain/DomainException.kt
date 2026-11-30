package br.com.ocartaxo.komilles.shared.domain

sealed class DomainException(
    override val message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class DestinationNotFoundException(
    val identifier: String,
) : DomainException("Destination '$identifier' was not found.")

class ReviewNotFoundException(
    val id: Long,
) : DomainException("Review '$id' was not found.")

class DestinationPhotoNotFoundException(
    val id: Long,
) : DomainException("Destination photo '$id' was not found.")

class InvalidMediaException(
    message: String,
) : DomainException(message)

class RateLimitExceededException(
    val retryAfterSeconds: Long,
) : DomainException("Rate limit exceeded. Try again in $retryAfterSeconds seconds.")

class DescriptionGenerationException(
    message: String,
    cause: Throwable? = null,
) : DomainException(message, cause)

class StorageUnavailableException(
    message: String,
    cause: Throwable? = null,
) : DomainException(message, cause)
