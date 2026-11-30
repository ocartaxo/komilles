package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.domain.destination.ChatGPTService
import br.com.ocartaxo.komilles.infra.config.StorageProperties
import br.com.ocartaxo.komilles.infra.exception.DestinationNotFoundException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DestinationService internal constructor(
    private val repository: DestinationRepository,
    private val chatGPTService: ChatGPTService,
    private val storageProperties: StorageProperties,
) {
    @Transactional
    fun create(request: DestinationCreateRequest): DestinationResponse {
        val description =
            request.description?.takeIf { it.isNotBlank() }
                ?: chatGPTService.generateDescription(request.name.trim())
        val saved = repository.save(request.toEntity(description))
        return saved.toResponse(storageProperties.publicBaseUrl)
    }

    @Transactional(readOnly = true)
    fun getById(id: Long): DestinationResponse = findEntityById(id).toResponse(storageProperties.publicBaseUrl)

    @Transactional(readOnly = true)
    fun list(
        name: String?,
        pageable: Pageable,
    ): Page<DestinationResponse> {
        val page =
            if (name.isNullOrBlank()) {
                repository.findAll(pageable)
            } else {
                repository.findByNameContainingIgnoreCase(name.trim(), pageable)
            }
        return page.map { it.toResponse(storageProperties.publicBaseUrl) }
    }

    @Transactional
    fun replace(
        id: Long,
        request: DestinationPutRequest,
    ): DestinationResponse {
        val destination = findEntityById(id)
        destination.replace(
            name = request.name,
            price = request.price,
            meta = request.meta,
            description = request.description,
        )
        return destination.toResponse(storageProperties.publicBaseUrl)
    }

    @Transactional
    fun patch(
        id: Long,
        request: DestinationPatchRequest,
    ): DestinationResponse {
        val destination = findEntityById(id)
        destination.applyPatch(
            name = request.name,
            price = request.price,
            meta = request.meta,
            description = request.description,
        )
        return destination.toResponse(storageProperties.publicBaseUrl)
    }

    @Transactional
    fun deleteById(id: Long) {
        val destination = findEntityById(id)
        repository.delete(destination)
    }

    internal fun findEntityById(id: Long): Destination =
        repository
            .findById(id)
            .orElseThrow { DestinationNotFoundException(id.toString()) }
}
