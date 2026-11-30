package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.Destination
import br.com.ocartaxo.komilles.destination.DestinationFixture
import java.time.Instant

object ReviewFixture {
    const val DEFAULT_ID = 100L
    const val DEFAULT_AUTHOR_NAME = "Marina Silva"
    const val DEFAULT_AUTHOR_PHOTO_URL = "https://cdn.komilles.test/avatars/marina.jpg"
    const val DEFAULT_COMMENT = "Unforgettable diving spots and crystal-clear beaches!"
    const val DEFAULT_RATING = 5

    fun entity(
        id: Long? = DEFAULT_ID,
        destination: Destination = DestinationFixture.entity(),
        authorName: String = DEFAULT_AUTHOR_NAME,
        authorPhotoUrl: String? = DEFAULT_AUTHOR_PHOTO_URL,
        comment: String = DEFAULT_COMMENT,
        rating: Int? = DEFAULT_RATING,
        createdAt: Instant = Instant.parse("2026-01-15T14:30:00Z"),
        updatedAt: Instant = createdAt,
    ): Review = Review(
        id = id,
        destination = destination,
        authorName = authorName,
        authorPhotoUrl = authorPhotoUrl,
        comment = comment,
        rating = rating,
    ).apply {
        this.createdAt = createdAt
        this.updatedAt = updatedAt
    }

    fun createRequest(
        authorName: String = DEFAULT_AUTHOR_NAME,
        authorPhotoUrl: String? = DEFAULT_AUTHOR_PHOTO_URL,
        comment: String = DEFAULT_COMMENT,
        rating: Int? = DEFAULT_RATING,
    ): ReviewCreateRequest = ReviewCreateRequest(
        authorName = authorName,
        authorPhotoUrl = authorPhotoUrl,
        comment = comment,
        rating = rating,
    )

    fun patchRequest(
        authorName: String? = null,
        authorPhotoUrl: String? = null,
        comment: String? = null,
        rating: Int? = null,
    ): ReviewPatchRequest = ReviewPatchRequest(
        authorName = authorName,
        authorPhotoUrl = authorPhotoUrl,
        comment = comment,
        rating = rating,
    )
}
