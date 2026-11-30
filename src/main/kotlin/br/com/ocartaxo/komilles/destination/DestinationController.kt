package br.com.ocartaxo.komilles.destination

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
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder

@RestController
@RequestMapping("/api/v1/destinations")
@Tag(name = "Destinations", description = "Operations for managing travel destinations")
class DestinationController(
    private val destinationService: DestinationService,
) {
    @PostMapping
    @Operation(
        summary = "Create a new destination",
        description = "Creates a travel destination, generating an AI description when omitted.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun create(
        @Valid @RequestBody request: DestinationCreateRequest,
        uriBuilder: UriComponentsBuilder,
    ): ResponseEntity<DestinationResponse> {
        val created = destinationService.create(request)
        val location =
            uriBuilder
                .path("/api/v1/destinations/{id}")
                .buildAndExpand(created.id)
                .toUri()
        return ResponseEntity.created(location).body(created)
    }

    @GetMapping
    @Operation(
        summary = "List destinations",
        description = "Returns a paginated list of destinations, optionally filtered by name.",
    )
    fun list(
        @RequestParam(required = false) name: String? = null,
        @ParameterObject pageable: Pageable,
    ): ResponseEntity<Page<DestinationResponse>> =
        ResponseEntity.ok(destinationService.list(name, pageable))

    @GetMapping("/{id}")
    @Operation(
        summary = "Get destination by ID",
        description = "Returns details and photos for a single destination.",
    )
    fun getById(
        @PathVariable id: Long,
    ): ResponseEntity<DestinationResponse> =
        ResponseEntity.ok(destinationService.getById(id))

    @PutMapping("/{id}")
    @Operation(
        summary = "Replace destination",
        description = "Replaces all mutable fields of an existing destination.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun replace(
        @PathVariable id: Long,
        @Valid @RequestBody request: DestinationPutRequest,
    ): ResponseEntity<DestinationResponse> =
        ResponseEntity.ok(destinationService.replace(id, request))

    @PatchMapping("/{id}")
    @Operation(
        summary = "Partially update destination",
        description = "Updates only the provided fields of an existing destination.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun patch(
        @PathVariable id: Long,
        @Valid @RequestBody request: DestinationPatchRequest,
    ): ResponseEntity<DestinationResponse> =
        ResponseEntity.ok(destinationService.patch(id, request))

    @DeleteMapping("/{id}")
    @Operation(
        summary = "Delete destination",
        description = "Deletes an existing destination and its associated photos and reviews.",
    )
    @SecurityRequirement(name = OpenApiConfig.BEARER_SECURITY_SCHEME)
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Unit> {
        destinationService.deleteById(id)
        return ResponseEntity.noContent().build()
    }
}
