package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.infra.openapi.OpenApiConfig
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder

@RestController
@Tag(name = "Reviews", description = "Operations for managing visitor reviews")
class ReviewController(
    private val reviewService: ReviewService,
) {
    @PostMapping("/api/v1/destinations/{destinationId}/reviews")
    @Operation(
        summary = "Create a review for a destination",
        description = "Adds a visitor review to the specified destination.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun create(
        @PathVariable destinationId: Long,
        @Valid @RequestBody request: ReviewCreateRequest,
        uriBuilder: UriComponentsBuilder,
    ): ResponseEntity<ReviewResponse> {
        val created = reviewService.create(destinationId, request)
        val location =
            uriBuilder
                .path("/api/v1/reviews/{id}")
                .buildAndExpand(created.id)
                .toUri()
        return ResponseEntity.created(location).body(created)
    }

    @GetMapping("/api/v1/destinations/{destinationId}/reviews")
    @Operation(
        summary = "List reviews by destination",
        description = "Returns a paginated list of reviews for a destination ordered by newest first.",
    )
    fun listByDestination(
        @PathVariable destinationId: Long,
        @ParameterObject pageable: Pageable,
    ): ResponseEntity<Page<ReviewResponse>> =
        ResponseEntity.ok(reviewService.listByDestination(destinationId, pageable))

    @GetMapping("/api/v1/reviews/{id}")
    @Operation(
        summary = "Get review by ID",
        description = "Returns details of a single visitor review.",
    )
    fun getById(
        @PathVariable id: Long,
    ): ResponseEntity<ReviewResponse> =
        ResponseEntity.ok(reviewService.getById(id))

    @PatchMapping("/api/v1/reviews/{id}")
    @Operation(
        summary = "Partially update review",
        description = "Updates only the provided fields of an existing visitor review.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun patch(
        @PathVariable id: Long,
        @Valid @RequestBody request: ReviewPatchRequest,
    ): ResponseEntity<ReviewResponse> =
        ResponseEntity.ok(reviewService.patch(id, request))

    @DeleteMapping("/api/v1/reviews/{id}")
    @Operation(
        summary = "Delete review",
        description = "Deletes an existing visitor review.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Unit> {
        reviewService.deleteById(id)
        return ResponseEntity.noContent().build()
    }
}
