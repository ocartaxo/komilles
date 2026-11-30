package br.com.ocartaxo.komilles.controller

import br.com.ocartaxo.komilles.review.ReviewCreateRequest
import br.com.ocartaxo.komilles.review.ReviewPatchRequest
import br.com.ocartaxo.komilles.review.ReviewResponse
import br.com.ocartaxo.komilles.review.ReviewService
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
@RequestMapping("/api/depoimentos")
class ReviewsController(
    private val service: ReviewService,
) {
    @PostMapping
    fun create(
        @RequestParam destinationId: Long,
        @Valid @RequestBody request: ReviewCreateRequest,
        builder: UriComponentsBuilder,
    ): ResponseEntity<ReviewResponse> {
        val review = service.create(destinationId, request)
        val uri = builder.path("/api/depoimentos/{id}").buildAndExpand(review.id).toUri()
        return ResponseEntity.created(uri).body(review)
    }

    @GetMapping
    fun list(
        @RequestParam destinationId: Long,
        @PageableDefault(size = 10) pageable: Pageable,
    ): ResponseEntity<Page<ReviewResponse>> = ResponseEntity.ok(service.listByDestination(destinationId, pageable))

    @GetMapping("/{id}")
    fun show(
        @PathVariable id: Long,
    ): ResponseEntity<ReviewResponse> = ResponseEntity.ok(service.getById(id))

    @PatchMapping("/{id}")
    fun patch(
        @PathVariable id: Long,
        @Valid @RequestBody request: ReviewPatchRequest,
    ): ResponseEntity<ReviewResponse> = ResponseEntity.ok(service.patch(id, request))

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Unit> {
        service.deleteById(id)
        return ResponseEntity.noContent().build()
    }
}
