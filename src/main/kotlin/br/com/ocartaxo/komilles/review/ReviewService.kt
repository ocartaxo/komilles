package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.DestinationService
import br.com.ocartaxo.komilles.shared.domain.ReviewNotFoundException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private val logger = KotlinLogging.logger {}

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
        logger.info { "Created review id=${saved.id} for destinationId=$destinationId" }
        return saved.toResponse()
    }

    @Transactional(readOnly = true)
    fun listByDestination(
        destinationId: Long,
        pageable: Pageable,
    ): Page<ReviewResponse> {
        destinationService.findEntityById(destinationId)
        val boundedPageable = boundPageable(pageable)
        return repository
            .findAllByDestinationIdOrderByCreatedAtDesc(destinationId, boundedPageable)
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
        val saved = repository.saveAndFlush(review)
        logger.info { "Patched review id=$id" }
        return saved.toResponse()
    }

    @Transactional
    fun deleteById(id: Long) {
        val review = findEntityById(id)
        repository.delete(review)
        logger.info { "Deleted review id=$id" }
    }

    private fun findEntityById(id: Long): Review =
        repository
            .findById(id)
            .orElseThrow { ReviewNotFoundException(id) }

    private fun boundPageable(pageable: Pageable): Pageable =
        if (pageable.isPaged && pageable.pageSize > DestinationService.MAX_PAGE_SIZE) {
            PageRequest.of(pageable.pageNumber, DestinationService.MAX_PAGE_SIZE, pageable.sort)
        } else {
            pageable
        }
}
