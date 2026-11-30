package br.com.ocartaxo.komilles.infra.ai

import com.fasterxml.jackson.annotation.JsonIgnoreProperties

internal data class OpenAiChatCompletionRequest(
    val model: String,
    val messages: List<OpenAiChatMessage>,
    val temperature: Double = DEFAULT_TEMPERATURE,
) {
    companion object {
        const val ROLE_SYSTEM = "system"
        const val ROLE_USER = "user"
        private const val DEFAULT_TEMPERATURE = 0.7
    }
}

internal data class OpenAiChatMessage(
    val role: String,
    val content: String,
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class OpenAiChatCompletionResponse(
    val id: String? = null,
    val choices: List<OpenAiChoice> = emptyList(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class OpenAiChoice(
    val index: Int = 0,
    val message: OpenAiChatMessageResponse? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
internal data class OpenAiChatMessageResponse(
    val role: String? = null,
    val content: String? = null,
)
