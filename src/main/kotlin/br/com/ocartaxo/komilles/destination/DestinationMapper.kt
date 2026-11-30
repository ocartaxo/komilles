package br.com.ocartaxo.komilles.destination

internal fun DestinationCreateRequest.toEntity(resolvedDescription: String): Destination =
    Destination(
        name = name.trim(),
        price = price,
        meta = meta?.trim()?.takeIf { it.isNotEmpty() },
        description = resolvedDescription.trim(),
    )

internal fun DestinationPhoto.toSummaryResponse(publicBaseUrl: String): DestinationPhotoSummaryResponse {
    val normalizedBase = publicBaseUrl.trimEnd('/')
    val normalizedKey = objectKey.trimStart('/')
    return DestinationPhotoSummaryResponse(
        id = checkNotNull(id) { "DestinationPhoto id must not be null when mapping to response" },
        objectKey = objectKey,
        url = "$normalizedBase/$normalizedKey",
        isCover = isCover,
        displayOrder = displayOrder,
        createdAt = createdAt,
    )
}

internal fun Destination.toResponse(publicBaseUrl: String): DestinationResponse =
    DestinationResponse(
        id = checkNotNull(id) { "Destination id must not be null when mapping to response" },
        name = name,
        price = price,
        meta = meta,
        description = description,
        photos = photos.map { it.toSummaryResponse(publicBaseUrl) },
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
