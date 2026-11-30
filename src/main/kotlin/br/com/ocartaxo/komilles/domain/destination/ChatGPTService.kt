package br.com.ocartaxo.komilles.domain.destination

import br.com.ocartaxo.komilles.infra.config.OpenAiProperties
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Component

private val logger = KotlinLogging.logger {}

@Component
class ChatGPTService(
    private val openAiProperties: OpenAiProperties,
) {
    fun generateDescription(
        locationName: String,
        length: Int = 100,
    ): String {
        logger.info {
            "Generating description for '$locationName' (maxLength=$length, model=${openAiProperties.model})"
        }
        return "$locationName is an unforgettable travel destination."
    }
}
