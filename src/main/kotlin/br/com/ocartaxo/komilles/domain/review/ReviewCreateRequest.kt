package br.com.ocartaxo.komilles.domain.review

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class ReviewCreateRequest(
    @field:NotBlank
    @JsonProperty("usuario")
    val username: String,
    @field:NotBlank
    @JsonProperty("depoimento")
    val review: String,
    @JsonProperty("foto")
    val photo: String,
)
