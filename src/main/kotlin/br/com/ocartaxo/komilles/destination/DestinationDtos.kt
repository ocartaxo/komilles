package br.com.ocartaxo.komilles.destination

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

data class DestinationCreateRequest(
    @field:NotBlank(message = "Destination name must not be blank")
    @field:Size(max = Destination.MAX_NAME_LENGTH, message = "Destination name must have at most 255 characters")
    val name: String,
    @field:NotNull(message = "Destination price is required")
    @field:Positive(message = "Destination price must be positive")
    @field:Digits(
        integer = 10,
        fraction = 2,
        message = "Destination price must have up to 10 integer and 2 fraction digits",
    )
    val price: BigDecimal,
    @field:Size(max = Destination.MAX_META_LENGTH, message = "Meta summary must have at most 160 characters")
    val meta: String? = null,
    @field:Size(max = MAX_DESCRIPTION_LENGTH, message = "Description must have at most 5000 characters")
    val description: String? = null,
) {
    companion object {
        const val MAX_DESCRIPTION_LENGTH = 5000
    }
}

data class DestinationPutRequest(
    @field:NotBlank(message = "Destination name must not be blank")
    @field:Size(max = Destination.MAX_NAME_LENGTH, message = "Destination name must have at most 255 characters")
    val name: String,
    @field:NotNull(message = "Destination price is required")
    @field:Positive(message = "Destination price must be positive")
    @field:Digits(
        integer = 10,
        fraction = 2,
        message = "Destination price must have up to 10 integer and 2 fraction digits",
    )
    val price: BigDecimal,
    @field:Size(max = Destination.MAX_META_LENGTH, message = "Meta summary must have at most 160 characters")
    val meta: String? = null,
    @field:NotBlank(message = "Destination description must not be blank")
    @field:Size(
        max = DestinationCreateRequest.MAX_DESCRIPTION_LENGTH,
        message = "Description must have at most 5000 characters",
    )
    val description: String,
)

data class DestinationPatchRequest(
    @field:Pattern(regexp = "(?s).*\\S.*", message = "Destination name must not be blank")
    @field:Size(
        min = 1,
        max = Destination.MAX_NAME_LENGTH,
        message = "Destination name must be between 1 and 255 characters",
    )
    val name: String? = null,
    @field:Positive(message = "Destination price must be positive")
    @field:Digits(
        integer = 10,
        fraction = 2,
        message = "Destination price must have up to 10 integer and 2 fraction digits",
    )
    val price: BigDecimal? = null,
    @field:Size(max = Destination.MAX_META_LENGTH, message = "Meta summary must have at most 160 characters")
    val meta: String? = null,
    @field:Pattern(regexp = "(?s).*\\S.*", message = "Destination description must not be blank")
    @field:Size(
        min = 1,
        max = DestinationCreateRequest.MAX_DESCRIPTION_LENGTH,
        message = "Description must be between 1 and 5000 characters",
    )
    val description: String? = null,
)

data class DestinationPhotoSummaryResponse(
    val id: Long,
    val objectKey: String,
    val url: String,
    val isCover: Boolean,
    val displayOrder: Int,
    val createdAt: Instant,
)

data class DestinationResponse(
    val id: Long,
    val name: String,
    val price: BigDecimal,
    val meta: String?,
    val description: String,
    val photos: List<DestinationPhotoSummaryResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
)
