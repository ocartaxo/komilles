package br.com.ocartaxo.komilles.infra.exception

class DestinationNotFoundException(
    val identifier: String,
) : RuntimeException("Destination with identifier '$identifier' was not found")

class ReviewNotFoundException(
    val id: Long,
) : RuntimeException("Review with id '$id' was not found")
