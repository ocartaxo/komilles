package br.com.ocartaxo.komilles.media

import br.com.ocartaxo.komilles.destination.DestinationPhoto
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.Instant

data class PhotoPresignRequest(
    @field:NotBlank(message = "Content type must not be blank")
    @field:Pattern(
        regexp = ALLOWED_CONTENT_TYPE_REGEX,
        message = "Content type must be one of: image/jpeg, image/png, image/webp",
    )
    val contentType: String,
    @field:Positive(message = "Content length must be positive")
    val contentLength: Long,
) {
    companion object {
        const val ALLOWED_CONTENT_TYPE_REGEX = "^image/(jpeg|png|webp)$"
    }
}

data class PhotoPresignResponse(
    val objectKey: String,
    val uploadUrl: String,
    val expiresAt: Instant,
    val requiredHeaders: Map<String, String>,
)

data class DestinationPhotoRegisterRequest(
    @field:NotBlank(message = "Object key must not be blank")
    @field:Size(
        max = DestinationPhoto.MAX_OBJECT_KEY_LENGTH,
        message = "Object key must have at most 512 characters",
    )
    val objectKey: String,
    val isCover: Boolean = false,
    @field:PositiveOrZero(message = "Display order must be zero or positive")
    val displayOrder: Int = 0,
)

data class DestinationPhotoResponse(
    val id: Long,
    val destinationId: Long,
    val objectKey: String,
    val url: String,
    val isCover: Boolean,
    val displayOrder: Int,
    val createdAt: Instant,
)
