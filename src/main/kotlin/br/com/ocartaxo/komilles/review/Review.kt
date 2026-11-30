package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.Destination
import br.com.ocartaxo.komilles.shared.domain.AuditableEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.proxy.HibernateProxy
import org.hibernate.type.SqlTypes

@Entity
@Table(name = "reviews")
class Review(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_id", nullable = false)
    var destination: Destination,
    @Column(name = "author_name", nullable = false, length = MAX_AUTHOR_NAME_LENGTH)
    var authorName: String,
    @Column(name = "author_photo_url", length = MAX_AUTHOR_PHOTO_URL_LENGTH)
    var authorPhotoUrl: String? = null,
    @Column(name = "comment", nullable = false, length = MAX_COMMENT_LENGTH)
    var comment: String,
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "rating")
    var rating: Int? = null,
) : AuditableEntity() {
    init {
        validateRating(rating)
    }

    val destinationId: Long
        get() {
            val target: Any = destination
            return if (target is HibernateProxy) {
                target.hibernateLazyInitializer.identifier as Long
            } else {
                checkNotNull(destination.id) { "Destination must be persisted before reading destinationId" }
            }
        }

    fun applyPatch(
        authorName: String? = null,
        authorPhotoUrl: String? = null,
        comment: String? = null,
        rating: Int? = null,
    ) {
        authorName?.let {
            require(it.isNotBlank()) { "Author name must not be blank" }
            this.authorName = it.trim()
        }
        authorPhotoUrl?.let {
            this.authorPhotoUrl = it.trim().takeIf { trimmed -> trimmed.isNotEmpty() }
        }
        comment?.let {
            require(it.isNotBlank()) { "Review comment must not be blank" }
            this.comment = it.trim()
        }
        rating?.let {
            validateRating(it)
            this.rating = it
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || effectiveClass(this) != effectiveClass(other)) return false
        other as Review
        return id != null && id == other.id
    }

    override fun hashCode(): Int = effectiveClass(this).hashCode()

    override fun toString(): String =
        "Review(id=$id, authorName='$authorName', rating=$rating, version=$version)"

    companion object {
        const val MAX_AUTHOR_NAME_LENGTH = 255
        const val MAX_AUTHOR_PHOTO_URL_LENGTH = 500
        const val MAX_COMMENT_LENGTH = 1000
        const val MIN_RATING = 1
        const val MAX_RATING = 5

        private fun validateRating(value: Int?) {
            if (value != null) {
                require(value in MIN_RATING..MAX_RATING) {
                    "Rating must be between $MIN_RATING and $MAX_RATING"
                }
            }
        }

        private fun effectiveClass(instance: Any): Class<*> =
            if (instance is HibernateProxy) {
                instance.hibernateLazyInitializer.persistentClass
            } else {
                instance.javaClass
            }
    }
}
