package br.com.ocartaxo.komilles.domain.destination

import br.com.ocartaxo.komilles.infra.exception.DestinationNotFoundException
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class DestinationService(
    private val repository: DestinationRepository,
    private val chatGPTService: ChatGPTService,
) {
    fun create(body: DestinationCreateRequest): DestinationResponse {
        if (body.description.isNullOrBlank()) {
            body.description = chatGPTService.generateDescription(body.name)
        }
        val entity = DestinationMapper.toEntity(body)
        repository.save(entity)
        return DestinationMapper.toDTO(entity)
    }

    fun getById(id: Int): DestinationResponse =
        repository
            .findById(id)
            .orElseThrow { DestinationNotFoundException("${id}(id)") }
            .let(DestinationMapper::toDTO)

    fun getByName(destinationName: String) =
        repository
            .findDestinationByName(destinationName)
            .orElseThrow { DestinationNotFoundException(destinationName) }

    fun getAll(pageable: Pageable) = repository.findAll(pageable).map(DestinationMapper::toDTO)

    fun update(body: DestinationUpdateRequest): DestinationResponse {
        val dest =
            repository
                .findById(body.id)
                .orElseThrow { DestinationNotFoundException(body.id.toString()) }
        dest.update(body)
        return DestinationMapper.toDTO(dest)
    }

    fun deleteById(id: Int) {
        repository.deleteById(id)
    }
}
