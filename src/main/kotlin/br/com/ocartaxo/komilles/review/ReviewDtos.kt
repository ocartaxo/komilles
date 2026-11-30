package br.com.ocartaxo.komilles.review

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

data class ReviewCreateRequest(
    @field:NotBlank(message = "Author name must not be blank")
    @field:Size(max = Review.MAX_AUTHOR_NAME_LENGTH, message = "Author name must have at most 255 characters")
    val authorName: String,
    @field:Size(max = Review.MAX_AUTHOR_PHOTO_URL_LENGTH, message = "Author photo URL must have at most 500 characters")
    val authorPhotoUrl: String? = null,
    @field:NotBlank(message = "Comment must not be blank")
    @field:Size(max = Review.MAX_COMMENT_LENGTH, message = "Comment must have at most 1000 characters")
    val comment: String,
    @field:Min(value = 1, message = "Rating must be at least 1")
    @field:Max(value = 5, message = "Rating must be at most 5")
    val rating: Int? = null,
)

data class ReviewPatchRequest(
    @field:Pattern(regexp = "(?s).*\\S.*", message = "Author name must not be blank")
    @field:Size(
        min = 1,
        max = Review.MAX_AUTHOR_NAME_LENGTH,
        message = "Author name must be between 1 and 255 characters",
    )
    val authorName: String? = null,
    @field:Size(max = Review.MAX_AUTHOR_PHOTO_URL_LENGTH, message = "Author photo URL must have at most 500 characters")
    val authorPhotoUrl: String? = null,
    @field:Pattern(regexp = "(?s).*\\S.*", message = "Comment must not be blank")
    @field:Size(min = 1, max = Review.MAX_COMMENT_LENGTH, message = "Comment must be between 1 and 1000 characters")
    val comment: String? = null,
    @field:Min(value = 1, message = "Rating must be at least 1")
    @field:Max(value = 5, message = "Rating must be at most 5")
    val rating: Int? = null,
)

data class ReviewResponse(
    val id: Long,
    val destinationId: Long,
    val authorName: String,
    val authorPhotoUrl: String?,
    val comment: String,
    val rating: Int?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
