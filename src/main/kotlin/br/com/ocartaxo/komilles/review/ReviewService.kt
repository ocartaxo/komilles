package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.DestinationService
import br.com.ocartaxo.komilles.infra.exception.ReviewNotFoundException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ReviewService internal constructor(
    private val repository: ReviewRepository,
    private val destinationService: DestinationService,
) {
    @Transactional
    fun create(
        destinationId: Long,
        request: ReviewCreateRequest,
    ): ReviewResponse {
        val destination = destinationService.findEntityById(destinationId)
        val saved = repository.save(request.toEntity(destination))
        return saved.toResponse()
    }

    @Transactional(readOnly = true)
    fun listByDestination(
        destinationId: Long,
        pageable: Pageable,
    ): Page<ReviewResponse> {
        destinationService.findEntityById(destinationId)
        return repository
            .findAllByDestinationIdOrderByCreatedAtDesc(destinationId, pageable)
            .map(Review::toResponse)
    }

    @Transactional(readOnly = true)
    fun getById(id: Long): ReviewResponse = findEntityById(id).toResponse()

    @Transactional
    fun patch(
        id: Long,
        request: ReviewPatchRequest,
    ): ReviewResponse {
        val review = findEntityById(id)
        review.applyPatch(
            authorName = request.authorName,
            authorPhotoUrl = request.authorPhotoUrl,
            comment = request.comment,
            rating = request.rating,
        )
        return review.toResponse()
    }

    @Transactional
    fun deleteById(id: Long) {
        val review = findEntityById(id)
        repository.delete(review)
    }

    private fun findEntityById(id: Long): Review =
        repository
            .findById(id)
            .orElseThrow { ReviewNotFoundException(id) }
}
