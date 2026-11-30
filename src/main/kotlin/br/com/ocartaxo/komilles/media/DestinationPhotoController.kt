package br.com.ocartaxo.komilles.media

import br.com.ocartaxo.komilles.infra.openapi.OpenApiConfig
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder

@RestController
@RequestMapping("/api/v1/destinations/{destinationId}/photos")
@Tag(name = "Destination Photos", description = "Operations for presigned photo uploads and destination gallery")
class DestinationPhotoController(
    private val destinationPhotoService: DestinationPhotoService,
) {
    @PostMapping("/presign")
    @Operation(
        summary = "Generate presigned upload URL",
        description = "Generates a short-lived S3/MinIO presigned PUT URL for uploading a destination photo.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun presignUpload(
        @PathVariable destinationId: Long,
        @Valid @RequestBody request: PhotoPresignRequest,
    ): ResponseEntity<PhotoPresignResponse> {
        val response = destinationPhotoService.presignUpload(destinationId, request)
        return ResponseEntity.ok(response)
    }

    @PostMapping
    @Operation(
        summary = "Register destination photo",
        description = "Registers a previously uploaded S3/MinIO object key as a photo of the destination.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun registerPhoto(
        @PathVariable destinationId: Long,
        @Valid @RequestBody request: DestinationPhotoRegisterRequest,
        uriBuilder: UriComponentsBuilder,
    ): ResponseEntity<DestinationPhotoResponse> {
        val created = destinationPhotoService.registerPhoto(destinationId, request)
        val location =
            uriBuilder
                .path("/api/v1/destinations/{destinationId}/photos/{photoId}")
                .buildAndExpand(destinationId, created.id)
                .toUri()
        return ResponseEntity.created(location).body(created)
    }

    @GetMapping
    @Operation(
        summary = "List destination photos",
        description = "Returns all photos associated with a destination ordered by displayOrder and ID.",
    )
    fun listPhotos(
        @PathVariable destinationId: Long,
    ): ResponseEntity<List<DestinationPhotoResponse>> {
        val photos = destinationPhotoService.listPhotos(destinationId)
        return ResponseEntity.ok(photos)
    }

    @DeleteMapping("/{photoId}")
    @Operation(
        summary = "Delete destination photo",
        description = "Removes a photo from the destination and cleans up the underlying object in storage.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun deletePhoto(
        @PathVariable destinationId: Long,
        @PathVariable photoId: Long,
    ): ResponseEntity<Unit> {
        destinationPhotoService.deletePhoto(destinationId, photoId)
        return ResponseEntity.noContent().build()
    }
}
