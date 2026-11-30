package br.com.ocartaxo.komilles.infra.storage

import br.com.ocartaxo.komilles.infra.config.StorageProperties
import br.com.ocartaxo.komilles.media.PhotoStoragePort
import br.com.ocartaxo.komilles.media.PresignedUpload
import br.com.ocartaxo.komilles.shared.domain.StorageUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest

private val logger = KotlinLogging.logger {}

@Component
internal class S3PhotoStorageAdapter(
    private val s3Client: S3Client,
    private val s3Presigner: S3Presigner,
    private val storageProperties: StorageProperties,
) : PhotoStoragePort {
    override fun generatePresignedUpload(
        objectKey: String,
        contentType: String,
        contentLength: Long,
    ): PresignedUpload {
        try {
            val putObjectRequest =
                PutObjectRequest
                    .builder()
                    .bucket(storageProperties.bucket)
                    .key(objectKey)
                    .contentType(contentType)
                    .contentLength(contentLength)
                    .build()

            val presignRequest =
                PutObjectPresignRequest
                    .builder()
                    .signatureDuration(storageProperties.presignTtl)
                    .putObjectRequest(putObjectRequest)
                    .build()

            val presigned = s3Presigner.presignPutObject(presignRequest)
            val headers =
                buildMap {
                    put(CONTENT_TYPE_HEADER, contentType)
                    presigned.signedHeaders().forEach { (name, values) ->
                        if (!name.equals(HOST_HEADER, ignoreCase = true) && values.isNotEmpty()) {
                            put(name, values.joinToString(","))
                        }
                    }
                }

            return PresignedUpload(
                objectKey = objectKey,
                uploadUrl = presigned.url().toExternalForm(),
                expiresAt = presigned.expiration(),
                requiredHeaders = headers,
            )
        } catch (ex: SdkException) {
            logger.error(ex) { "Failed to presign S3 upload for objectKey='$objectKey'" }
            throw StorageUnavailableException(
                message = "Object storage is temporarily unavailable for presigning uploads.",
                cause = ex,
            )
        }
    }

    override fun deleteObject(objectKey: String) {
        try {
            val request =
                DeleteObjectRequest
                    .builder()
                    .bucket(storageProperties.bucket)
                    .key(objectKey)
                    .build()
            s3Client.deleteObject(request)
            logger.debug { "Deleted object '$objectKey' from bucket '${storageProperties.bucket}'" }
        } catch (ex: SdkException) {
            logger.error(ex) { "Failed to delete S3 object '$objectKey'" }
            throw StorageUnavailableException(
                message = "Object storage is temporarily unavailable for deleting objects.",
                cause = ex,
            )
        }
    }

    companion object {
        private const val CONTENT_TYPE_HEADER = "Content-Type"
        private const val HOST_HEADER = "Host"
    }
}
