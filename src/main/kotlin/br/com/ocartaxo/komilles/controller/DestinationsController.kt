package br.com.ocartaxo.komilles.controller

import br.com.ocartaxo.komilles.destination.DestinationCreateRequest
import br.com.ocartaxo.komilles.destination.DestinationPatchRequest
import br.com.ocartaxo.komilles.destination.DestinationResponse
import br.com.ocartaxo.komilles.destination.DestinationService
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder

@RestController
@RequestMapping("/api/destinos")
class DestinationsController(
    private val service: DestinationService,
) {
    @PostMapping
    fun create(
        @Valid @RequestBody body: DestinationCreateRequest,
        builder: UriComponentsBuilder,
    ): ResponseEntity<DestinationResponse> {
        val destination = service.create(body)
        val uri = builder.path("/api/destinos/{id}").buildAndExpand(destination.id).toUri()
        return ResponseEntity.created(uri).body(destination)
    }

    @GetMapping("/{id}")
    fun show(
        @PathVariable id: Long,
    ): ResponseEntity<DestinationResponse> = ResponseEntity.ok(service.getById(id))

    @GetMapping
    fun list(
        @RequestParam(name = "name", required = false) name: String?,
        @PageableDefault(size = 10) pageable: Pageable,
    ): ResponseEntity<Page<DestinationResponse>> = ResponseEntity.ok(service.list(name, pageable))

    @PatchMapping("/{id}")
    fun patch(
        @PathVariable id: Long,
        @Valid @RequestBody body: DestinationPatchRequest,
    ): ResponseEntity<DestinationResponse> = ResponseEntity.ok(service.patch(id, body))

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Unit> {
        service.deleteById(id)
        return ResponseEntity.noContent().build()
    }
}
