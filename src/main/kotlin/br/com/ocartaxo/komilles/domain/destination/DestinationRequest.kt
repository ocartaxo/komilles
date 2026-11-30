package br.com.ocartaxo.komilles.domain.destination

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive

data class DestinationRequest(
    @field:NotBlank
    @JsonProperty("destino")
    val name: String,
    @field:NotBlank
    @JsonProperty("foto")
    val photo: String,
    @field:Positive
    @JsonProperty("preco")
    val price: Double,
)
