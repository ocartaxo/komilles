package br.com.ocartaxo.komilles.destination

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import org.hibernate.proxy.HibernateProxy
import java.time.Instant

@Entity
@Table(name = "destination_photos")
class DestinationPhoto(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_id", nullable = false)
    var destination: Destination,
    @Column(name = "object_key", nullable = false, length = MAX_OBJECT_KEY_LENGTH)
    var objectKey: String,
    @Column(name = "is_cover", nullable = false)
    var isCover: Boolean = false,
    @Column(name = "display_order", nullable = false)
    var displayOrder: Int = 0,
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    internal fun onCreate() {
        createdAt = Instant.now()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || effectiveClass(this) != effectiveClass(other)) return false
        other as DestinationPhoto
        return id != null && id == other.id
    }

    override fun hashCode(): Int = effectiveClass(this).hashCode()

    override fun toString(): String =
        "DestinationPhoto(id=$id, objectKey='$objectKey', " +
            "isCover=$isCover, displayOrder=$displayOrder)"

    companion object {
        const val MAX_OBJECT_KEY_LENGTH = 512

        private fun effectiveClass(instance: Any): Class<*> =
            if (instance is HibernateProxy) {
                instance.hibernateLazyInitializer.persistentClass
            } else {
                instance.javaClass
            }
    }
}
