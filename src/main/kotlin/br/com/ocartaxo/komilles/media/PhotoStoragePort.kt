package br.com.ocartaxo.komilles.media

import java.time.Instant

data class PresignedUpload(
    val objectKey: String,
    val uploadUrl: String,
    val expiresAt: Instant,
    val requiredHeaders: Map<String, String> = emptyMap(),
)

interface PhotoStoragePort {
    fun generatePresignedUpload(
        objectKey: String,
        contentType: String,
        contentLength: Long,
    ): PresignedUpload

    fun deleteObject(objectKey: String) {}
}
