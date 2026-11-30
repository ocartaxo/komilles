package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.domain.destination.ChatGPTService
import br.com.ocartaxo.komilles.infra.config.StorageProperties
import br.com.ocartaxo.komilles.shared.domain.DestinationNotFoundException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private val logger = KotlinLogging.logger {}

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
        logger.info { "Created destination id=${saved.id} name='${saved.name}'" }
        return saved.toResponse(storageProperties.publicBaseUrl)
    }

    @Transactional(readOnly = true)
    fun getById(id: Long): DestinationResponse =
        findEntityById(id).toResponse(storageProperties.publicBaseUrl)

    @Transactional(readOnly = true)
    fun list(
        name: String?,
        pageable: Pageable,
    ): Page<DestinationResponse> {
        val boundedPageable = boundPageable(pageable)
        val page =
            if (name.isNullOrBlank()) {
                repository.findAll(boundedPageable)
            } else {
                repository.findByNameContainingIgnoreCase(name.trim(), boundedPageable)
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
        val saved = repository.saveAndFlush(destination)
        logger.info { "Replaced destination id=$id" }
        return saved.toResponse(storageProperties.publicBaseUrl)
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
        val saved = repository.saveAndFlush(destination)
        logger.info { "Patched destination id=$id" }
        return saved.toResponse(storageProperties.publicBaseUrl)
    }

    @Transactional
    fun deleteById(id: Long) {
        val destination = findEntityById(id)
        repository.delete(destination)
        logger.info { "Deleted destination id=$id" }
    }

    internal fun findEntityById(id: Long): Destination =
        repository
            .findById(id)
            .orElseThrow { DestinationNotFoundException(id.toString()) }

    private fun boundPageable(pageable: Pageable): Pageable =
        if (pageable.isPaged && pageable.pageSize > MAX_PAGE_SIZE) {
            PageRequest.of(pageable.pageNumber, MAX_PAGE_SIZE, pageable.sort)
        } else {
            pageable
        }

    companion object {
        const val MAX_PAGE_SIZE = 50
    }
}
