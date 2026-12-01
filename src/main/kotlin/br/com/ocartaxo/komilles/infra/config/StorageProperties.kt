package br.com.ocartaxo.komilles.infra.config

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties(prefix = "app.storage.s3")
data class StorageProperties(
    @field:NotBlank
    val endpoint: String,
    @field:NotBlank
    val publicBaseUrl: String,
    @field:NotBlank
    val region: String = "us-east-1",
    @field:NotBlank
    val bucket: String,
    @field:NotBlank
    val accessKey: String,
    @field:NotBlank
    val secretKey: String,
    val pathStyleAccess: Boolean = true,
    @field:NotNull
    val presignTtl: Duration = Duration.ofMinutes(DEFAULT_PRESIGN_TTL_MINUTES),
    @field:Positive
    val maxFileSizeBytes: Long = DEFAULT_MAX_FILE_SIZE_BYTES,
) {
    companion object {
        private const val DEFAULT_PRESIGN_TTL_MINUTES = 15L
        private const val DEFAULT_MAX_FILE_SIZE_BYTES = 5_242_880L
    }
}
