package br.com.ocartaxo.komilles.review

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

internal interface ReviewRepository : JpaRepository<Review, Long> {
    @Query("SELECT r FROM Review r WHERE r.destination.id = :destinationId ORDER BY r.createdAt DESC")
    fun findAllByDestinationIdOrderByCreatedAtDesc(
        @Param("destinationId") destinationId: Long,
        pageable: Pageable,
    ): Page<Review>
}
