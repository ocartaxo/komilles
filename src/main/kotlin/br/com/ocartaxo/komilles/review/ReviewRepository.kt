package br.com.ocartaxo.komilles.review

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

internal interface ReviewRepository : JpaRepository<Review, Long> {
    fun findAllByDestinationIdOrderByCreatedAtDesc(
        destinationId: Long,
        pageable: Pageable,
    ): Page<Review>
}
