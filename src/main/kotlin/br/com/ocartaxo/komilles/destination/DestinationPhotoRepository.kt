package br.com.ocartaxo.komilles.destination

import org.springframework.data.jpa.repository.JpaRepository

internal interface DestinationPhotoRepository : JpaRepository<DestinationPhoto, Long> {
    fun findAllByDestinationIdOrderByDisplayOrderAscIdAsc(destinationId: Long): List<DestinationPhoto>
}
