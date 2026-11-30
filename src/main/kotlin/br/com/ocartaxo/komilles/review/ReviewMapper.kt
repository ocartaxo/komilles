package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.Destination

internal fun ReviewCreateRequest.toEntity(destination: Destination): Review =
    Review(
        destination = destination,
        authorName = authorName.trim(),
        authorPhotoUrl = authorPhotoUrl?.trim()?.takeIf { it.isNotEmpty() },
        comment = comment.trim(),
        rating = rating,
    )

internal fun Review.toResponse(): ReviewResponse =
    ReviewResponse(
        id = checkNotNull(id) { "Review id must not be null when mapping to response" },
        destinationId = destinationId,
        authorName = authorName,
        authorPhotoUrl = authorPhotoUrl,
        comment = comment,
        rating = rating,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
