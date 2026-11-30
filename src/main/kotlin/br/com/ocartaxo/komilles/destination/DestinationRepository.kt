package br.com.ocartaxo.komilles.destination

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

internal interface DestinationRepository : JpaRepository<Destination, Long> {
    fun findByNameContainingIgnoreCase(
        name: String,
        pageable: Pageable,
    ): Page<Destination>
}
