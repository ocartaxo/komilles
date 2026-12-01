package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.infra.config.StorageProperties
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant

object DestinationFixture {
    const val DEFAULT_ID = 1L
    const val DEFAULT_NAME = "Fernando de Noronha"
    const val DEFAULT_META = "Tropical archipelago with crystal-clear waters"
    const val DEFAULT_DESCRIPTION =
        "Fernando de Noronha offers volcanic beaches, marine sanctuaries, and unforgettable sunsets."
    const val DEFAULT_PUBLIC_BASE_URL = "https://cdn.komilles.test/komilles-photos"
    val DEFAULT_PRICE: BigDecimal = BigDecimal("4250.00")

    fun entity(
        id: Long? = DEFAULT_ID,
        name: String = DEFAULT_NAME,
        price: BigDecimal = DEFAULT_PRICE,
        meta: String? = DEFAULT_META,
        description: String = DEFAULT_DESCRIPTION,
        createdAt: Instant = Instant.parse("2026-01-10T12:00:00Z"),
        updatedAt: Instant = createdAt,
    ): Destination = Destination(
        id = id,
        name = name,
        price = price,
        meta = meta,
        description = description,
    ).apply {
        this.createdAt = createdAt
        this.updatedAt = updatedAt
    }

    fun photoEntity(
        destination: Destination,
        id: Long? = 10L,
        objectKey: String = "destinations/${destination.id ?: DEFAULT_ID}/beach-cover.jpg",
        isCover: Boolean = true,
        displayOrder: Int = 0,
        createdAt: Instant = Instant.parse("2026-01-10T12:05:00Z"),
    ): DestinationPhoto = DestinationPhoto(
        id = id,
        destination = destination,
        objectKey = objectKey,
        isCover = isCover,
        displayOrder = displayOrder,
        createdAt = createdAt,
    )

    fun createRequest(
        name: String = DEFAULT_NAME,
        price: BigDecimal = DEFAULT_PRICE,
        meta: String? = DEFAULT_META,
        description: String? = DEFAULT_DESCRIPTION,
    ): DestinationCreateRequest = DestinationCreateRequest(
        name = name,
        price = price,
        meta = meta,
        description = description,
    )

    fun putRequest(
        name: String = "Kyoto",
        price: BigDecimal = BigDecimal("6890.50"),
        meta: String? = "Historic temples and bamboo groves",
        description: String = "Kyoto blends centuries-old shrines with vibrant culinary traditions.",
    ): DestinationPutRequest = DestinationPutRequest(
        name = name,
        price = price,
        meta = meta,
        description = description,
    )

    fun patchRequest(
        name: String? = null,
        price: BigDecimal? = null,
        meta: String? = null,
        description: String? = null,
    ): DestinationPatchRequest = DestinationPatchRequest(
        name = name,
        price = price,
        meta = meta,
        description = description,
    )

    fun storageProperties(
        publicBaseUrl: String = DEFAULT_PUBLIC_BASE_URL,
        maxFileSizeBytes: Long = 5_242_880L,
    ): StorageProperties = StorageProperties(
        endpoint = "http://localhost:9000",
        publicBaseUrl = publicBaseUrl,
        region = "us-east-1",
        bucket = "komilles-photos",
        accessKey = "test-access",
        secretKey = "test-secret",
        pathStyleAccess = true,
        presignTtl = Duration.ofMinutes(15),
        maxFileSizeBytes = maxFileSizeBytes,
    )
}
