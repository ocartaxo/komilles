package br.com.ocartaxo.komilles.review

import br.com.ocartaxo.komilles.destination.DestinationFixture
import br.com.ocartaxo.komilles.destination.DestinationService
import br.com.ocartaxo.komilles.shared.domain.DestinationNotFoundException
import br.com.ocartaxo.komilles.shared.domain.ReviewNotFoundException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import java.util.Optional

class ReviewServiceTest {
    private lateinit var repository: ReviewRepository
    private lateinit var destinationService: DestinationService
    private lateinit var service: ReviewService

    @BeforeEach
    fun setUp() {
        repository = mockk()
        destinationService = mockk()
        service =
            ReviewService(
                repository = repository,
                destinationService = destinationService,
            )
    }

    @Test
    fun `should create review linked to existing destination`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val request =
            ReviewFixture.createRequest(
                authorName = "  Carlos Mendes  ",
                comment = "  Spectacular reefs and friendly guides!  ",
                rating = 5,
            )
        every { destinationService.findEntityById(destinationId) } returns destination
        every { repository.save(any()) } answers {
            firstArg<Review>().apply { id = ReviewFixture.DEFAULT_ID }
        }

        val response = service.create(destinationId, request)

        assertEquals(ReviewFixture.DEFAULT_ID, response.id)
        assertEquals(destinationId, response.destinationId)
        assertEquals("Carlos Mendes", response.authorName)
        assertEquals("Spectacular reefs and friendly guides!", response.comment)
        assertEquals(5, response.rating)
    }

    @Test
    fun `should throw DestinationNotFoundException when creating review for missing destination`() {
        val missingDestinationId = 404L
        every {
            destinationService.findEntityById(missingDestinationId)
        } throws DestinationNotFoundException(missingDestinationId.toString())

        assertThrows(DestinationNotFoundException::class.java) {
            service.create(missingDestinationId, ReviewFixture.createRequest())
        }
        verify(exactly = 0) { repository.save(any()) }
    }

    @Test
    fun `should list paginated reviews by destination and bound excessive page size`() {
        val destinationId = DestinationFixture.DEFAULT_ID
        val destination = DestinationFixture.entity(id = destinationId)
        val review = ReviewFixture.entity(id = ReviewFixture.DEFAULT_ID, destination = destination)
        val pageableSlot = slot<Pageable>()

        every { destinationService.findEntityById(destinationId) } returns destination
        every {
            repository.findAllByDestinationIdOrderByCreatedAtDesc(destinationId, capture(pageableSlot))
        } returns PageImpl(listOf(review))

        val page = service.listByDestination(destinationId, PageRequest.of(0, 100))

        assertEquals(1, page.totalElements)
        assertEquals(ReviewFixture.DEFAULT_ID, page.content.first().id)
        assertEquals(DestinationService.MAX_PAGE_SIZE, pageableSlot.captured.pageSize)
    }

    @Test
    fun `should patch review preserving fields omitted in request`() {
        val destination = DestinationFixture.entity(id = DestinationFixture.DEFAULT_ID)
        val existing =
            ReviewFixture.entity(
                id = ReviewFixture.DEFAULT_ID,
                destination = destination,
                authorName = "Ana Paula",
                authorPhotoUrl = "https://cdn.komilles.test/avatars/ana.png",
                comment = "Great itinerary",
                rating = 3,
            )
        every { repository.findById(ReviewFixture.DEFAULT_ID) } returns Optional.of(existing)
        every { repository.saveAndFlush(existing) } returns existing

        val updatedRating = 5
        val response =
            service.patch(
                id = ReviewFixture.DEFAULT_ID,
                request =
                ReviewFixture.patchRequest(
                    comment = "Updated: truly exceptional experience",
                    rating = updatedRating,
                ),
            )

        assertEquals("Ana Paula", response.authorName)
        assertEquals("https://cdn.komilles.test/avatars/ana.png", response.authorPhotoUrl)
        assertEquals("Updated: truly exceptional experience", response.comment)
        assertEquals(updatedRating, response.rating)
    }

    @Test
    fun `should delete review when it exists`() {
        val existing = ReviewFixture.entity(id = ReviewFixture.DEFAULT_ID)
        every { repository.findById(ReviewFixture.DEFAULT_ID) } returns Optional.of(existing)
        every { repository.delete(existing) } just runs

        service.deleteById(ReviewFixture.DEFAULT_ID)

        verify(exactly = 1) { repository.delete(existing) }
    }

    @Test
    fun `should throw ReviewNotFoundException when review does not exist`() {
        val missingReviewId = 888L
        every { repository.findById(missingReviewId) } returns Optional.empty()

        assertThrows(ReviewNotFoundException::class.java) {
            service.getById(missingReviewId)
        }
        assertThrows(ReviewNotFoundException::class.java) {
            service.patch(missingReviewId, ReviewFixture.patchRequest(comment = "New comment"))
        }
        assertThrows(ReviewNotFoundException::class.java) {
            service.deleteById(missingReviewId)
        }
    }
}
