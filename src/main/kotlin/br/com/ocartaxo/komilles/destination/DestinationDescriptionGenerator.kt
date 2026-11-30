package br.com.ocartaxo.komilles.destination

interface DestinationDescriptionGenerator {
    fun generate(
        destinationName: String,
        maxCharsPerParagraph: Int = 100,
    ): String
}
