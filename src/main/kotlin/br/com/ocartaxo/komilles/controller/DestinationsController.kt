package br.com.ocartaxo.komilles.controller

import br.com.ocartaxo.komilles.domain.destination.DestinationCreateRequest
import br.com.ocartaxo.komilles.domain.destination.DestinationResponse
import br.com.ocartaxo.komilles.domain.destination.DestinationService
import br.com.ocartaxo.komilles.domain.destination.DestinationUpdateRequest
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder

@Tag(name = "Destinos", description = "CRUD para destinos")
@RestController
@RequestMapping("/api/destinos")
class DestinationsController(
    private val service: DestinationService,
) {
    @PostMapping
    fun create(
        @RequestBody body: DestinationCreateRequest,
        builder: UriComponentsBuilder,
    ): ResponseEntity<DestinationResponse> {
        val destination = service.create(body)
        val uri = builder.path("/api/destinos/{id}").buildAndExpand(destination.id).toUri()
        return ResponseEntity.created(uri).body(destination)
    }

    @GetMapping("/{id}")
    fun show(
        @PathVariable id: Int,
    ) = ResponseEntity.ok(service.getById(id))

    @GetMapping
    fun showByName(
        @RequestParam(name = "name") name: String,
    ) = ResponseEntity.ok(service.getByName(name))

    @GetMapping("/list")
    fun showAll(
        @PageableDefault(size = 10) pageable: Pageable,
    ) = ResponseEntity.ok(service.getAll(pageable))

    @RequestMapping(method = [RequestMethod.PUT, RequestMethod.PATCH])
    fun update(
        @RequestBody body: DestinationUpdateRequest,
    ) = ResponseEntity.ok(service.update(body))

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Int,
    ): ResponseEntity<Any> {
        service.deleteById(id)
        return ResponseEntity.noContent().build()
    }
}
