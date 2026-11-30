package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.shared.domain.AuditableEntity
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.hibernate.proxy.HibernateProxy
import java.math.BigDecimal
import java.math.RoundingMode

@Entity
@Table(name = "destinations")
class Destination(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @Column(name = "name", nullable = false, length = MAX_NAME_LENGTH)
    var name: String,
    price: BigDecimal,
    @Column(name = "meta", length = MAX_META_LENGTH)
    var meta: String? = null,
    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    var description: String,
) : AuditableEntity() {
    @Column(name = "price", nullable = false, precision = PRICE_PRECISION, scale = PRICE_SCALE)
    var price: BigDecimal = normalizePrice(price)

    @OneToMany(
        mappedBy = "destination",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("displayOrder ASC, id ASC")
    private val mutablePhotos: MutableList<DestinationPhoto> = mutableListOf()

    val photos: List<DestinationPhoto>
        get() = mutablePhotos.toList()

    fun replace(
        name: String,
        price: BigDecimal,
        meta: String?,
        description: String,
    ) {
        require(name.isNotBlank()) { "Destination name must not be blank" }
        require(price > BigDecimal.ZERO) { "Destination price must be positive" }
        require(description.isNotBlank()) { "Destination description must not be blank" }

        this.name = name.trim()
        this.price = normalizePrice(price)
        this.meta = meta?.trim()?.takeIf { it.isNotEmpty() }
        this.description = description.trim()
    }

    fun applyPatch(
        name: String? = null,
        price: BigDecimal? = null,
        meta: String? = null,
        description: String? = null,
    ) {
        name?.let {
            require(it.isNotBlank()) { "Destination name must not be blank" }
            this.name = it.trim()
        }
        price?.let {
            require(it > BigDecimal.ZERO) { "Destination price must be positive" }
            this.price = normalizePrice(it)
        }
        meta?.let {
            this.meta = it.trim().takeIf { trimmed -> trimmed.isNotEmpty() }
        }
        description?.let {
            require(it.isNotBlank()) { "Destination description must not be blank" }
            this.description = it.trim()
        }
    }

    fun addPhoto(
        objectKey: String,
        isCover: Boolean = false,
        displayOrder: Int = 0,
    ): DestinationPhoto {
        require(objectKey.isNotBlank()) { "Photo object key must not be blank" }
        if (isCover) {
            mutablePhotos.forEach { it.isCover = false }
        }
        val photo =
            DestinationPhoto(
                destination = this,
                objectKey = objectKey.trim(),
                isCover = isCover,
                displayOrder = displayOrder,
            )
        mutablePhotos.add(photo)
        return photo
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || effectiveClass(this) != effectiveClass(other)) return false
        other as Destination
        return id != null && id == other.id
    }

    override fun hashCode(): Int = effectiveClass(this).hashCode()

    override fun toString(): String = "Destination(id=$id, name='$name', price=$price, meta=$meta, version=$version)"

    companion object {
        const val MAX_NAME_LENGTH = 255
        const val MAX_META_LENGTH = 160
        const val PRICE_PRECISION = 12
        const val PRICE_SCALE = 2

        private fun normalizePrice(value: BigDecimal): BigDecimal = value.setScale(PRICE_SCALE, RoundingMode.HALF_UP)

        private fun effectiveClass(instance: Any): Class<*> =
            if (instance is HibernateProxy) {
                instance.hibernateLazyInitializer.persistentClass
            } else {
                instance.javaClass
            }
    }
}
