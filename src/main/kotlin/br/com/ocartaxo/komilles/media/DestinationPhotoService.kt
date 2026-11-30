package br.com.ocartaxo.komilles.media

import br.com.ocartaxo.komilles.destination.DestinationPhoto
import br.com.ocartaxo.komilles.destination.DestinationPhotoRepository
import br.com.ocartaxo.komilles.destination.DestinationRepository
import br.com.ocartaxo.komilles.destination.DestinationService
import br.com.ocartaxo.komilles.infra.config.StorageProperties
import br.com.ocartaxo.komilles.shared.domain.DestinationPhotoNotFoundException
import br.com.ocartaxo.komilles.shared.domain.InvalidMediaException
import br.com.ocartaxo.komilles.shared.domain.StorageUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
@Transactional
class DestinationPhotoService internal constructor(
    private val destinationService: DestinationService,
    private val destinationRepository: DestinationRepository,
    private val photoRepository: DestinationPhotoRepository,
    private val photoStoragePort: PhotoStoragePort,
    private val storageProperties: StorageProperties,
) {
    @Transactional(readOnly = true)
    fun presignUpload(
        destinationId: Long,
        request: PhotoPresignRequest,
    ): PhotoPresignResponse {
        val normalizedContentType = request.contentType.trim().lowercase(Locale.ROOT)
        val extension =
            CONTENT_TYPE_TO_EXTENSION[normalizedContentType]
                ?: throw InvalidMediaException(
                    "Unsupported content type '${request.contentType}'. " +
                        "Allowed types: image/jpeg, image/png, image/webp.",
                )

        if (request.contentLength <= 0 || request.contentLength > storageProperties.maxFileSizeBytes) {
            throw InvalidMediaException(
                "Content length ${request.contentLength} must be between 1 and " +
                    "${storageProperties.maxFileSizeBytes} bytes.",
            )
        }

        destinationService.findEntityById(destinationId)

        val objectKey = "$DESTINATIONS_PREFIX/$destinationId/${UUID.randomUUID()}.$extension"
        val presigned =
            photoStoragePort.generatePresignedUpload(
                objectKey = objectKey,
                contentType = normalizedContentType,
                contentLength = request.contentLength,
            )

        logger.info {
            "Generated presigned upload URL for destinationId=$destinationId objectKey='$objectKey'"
        }
        return PhotoPresignResponse(
            objectKey = presigned.objectKey,
            uploadUrl = presigned.uploadUrl,
            expiresAt = presigned.expiresAt,
            requiredHeaders = presigned.requiredHeaders,
        )
    }

    fun registerPhoto(
        destinationId: Long,
        request: DestinationPhotoRegisterRequest,
    ): DestinationPhotoResponse {
        val destination = destinationService.findEntityById(destinationId)
        val normalizedKey = validateObjectKeyForDestination(destinationId, request.objectKey)

        val addedPhoto =
            destination.addPhoto(
                objectKey = normalizedKey,
                isCover = request.isCover,
                displayOrder = request.displayOrder,
            )
        val savedDestination = destinationRepository.saveAndFlush(destination)
        val persistedPhoto =
            addedPhoto.takeIf { it.id != null }
                ?: savedDestination.photos.last { it.objectKey == normalizedKey }

        logger.info {
            "Registered photo id=${persistedPhoto.id} for destinationId=$destinationId objectKey='$normalizedKey'"
        }
        return persistedPhoto.toPhotoResponse(destinationId)
    }

    @Transactional(readOnly = true)
    fun listPhotos(destinationId: Long): List<DestinationPhotoResponse> {
        destinationService.findEntityById(destinationId)
        return photoRepository
            .findAllByDestinationIdOrderByDisplayOrderAscIdAsc(destinationId)
            .map { it.toPhotoResponse(destinationId) }
    }

    fun deletePhoto(
        destinationId: Long,
        photoId: Long,
    ) {
        destinationService.findEntityById(destinationId)
        val photo =
            photoRepository
                .findById(photoId)
                .filter { it.destination.id == destinationId }
                .orElseThrow { DestinationPhotoNotFoundException(photoId) }

        val objectKey = photo.objectKey
        photoRepository.delete(photo)
        photoRepository.flush()

        try {
            photoStoragePort.deleteObject(objectKey)
        } catch (ex: StorageUnavailableException) {
            logger.warn(ex) {
                "Failed to delete S3 object '$objectKey' after removing photo id=$photoId"
            }
        }
        logger.info { "Deleted photo id=$photoId for destinationId=$destinationId" }
    }

    private fun validateObjectKeyForDestination(
        destinationId: Long,
        rawObjectKey: String,
    ): String {
        val normalizedKey = rawObjectKey.trim()
        val expectedPrefix = "$DESTINATIONS_PREFIX/$destinationId/"
        val relativeKey = normalizedKey.removePrefix(expectedPrefix)
        val isSafeRelativeKey =
            normalizedKey.startsWith(expectedPrefix) &&
                relativeKey.isNotBlank() &&
                !normalizedKey.contains("..") &&
                !normalizedKey.contains('\\') &&
                !relativeKey.contains('/') &&
                normalizedKey.none { it.isISOControl() || it.isWhitespace() }

        if (!isSafeRelativeKey) {
            throw InvalidMediaException(
                "Object key '$rawObjectKey' is invalid or does not belong to destination '$destinationId'.",
            )
        }
        return normalizedKey
    }

    private fun DestinationPhoto.toPhotoResponse(destinationId: Long): DestinationPhotoResponse {
        val normalizedBase = storageProperties.publicBaseUrl.trimEnd('/')
        val normalizedKey = objectKey.trimStart('/')
        return DestinationPhotoResponse(
            id = checkNotNull(id) { "DestinationPhoto id must not be null when mapping to response" },
            destinationId = destinationId,
            objectKey = objectKey,
            url = "$normalizedBase/$normalizedKey",
            isCover = isCover,
            displayOrder = displayOrder,
            createdAt = createdAt,
        )
    }

    companion object {
        private const val DESTINATIONS_PREFIX = "destinations"
        private val CONTENT_TYPE_TO_EXTENSION =
            mapOf(
                "image/jpeg" to "jpg",
                "image/png" to "png",
                "image/webp" to "webp",
            )
    }
}
