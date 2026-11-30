package br.com.ocartaxo.komilles.destination

import br.com.ocartaxo.komilles.shared.domain.DestinationNotFoundException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import java.math.BigDecimal
import java.util.Optional

class DestinationServiceTest {
    private lateinit var repository: DestinationRepository
    private lateinit var descriptionGenerator: DestinationDescriptionGenerator
    private lateinit var service: DestinationService

    @BeforeEach
    fun setUp() {
        repository = mockk()
        descriptionGenerator = mockk()
        service =
            DestinationService(
                repository = repository,
                descriptionGenerator = descriptionGenerator,
                storageProperties = DestinationFixture.storageProperties(),
            )
    }

    @Test
    fun `should create destination with manual description without calling AI generator`() {
        val request =
            DestinationFixture.createRequest(
                name = "  Gramado  ",
                price = BigDecimal("1890.5"),
                meta = "  Mountain charm  ",
                description = "  Cozy winter getaway in Southern Brazil.  ",
            )
        val entitySlot = slot<Destination>()
        every { repository.save(capture(entitySlot)) } answers {
            entitySlot.captured.apply { id = DestinationFixture.DEFAULT_ID }
        }

        val response = service.create(request)

        assertEquals(DestinationFixture.DEFAULT_ID, response.id)
        assertEquals("Gramado", response.name)
        assertEquals(BigDecimal("1890.50"), response.price)
        assertEquals("Mountain charm", response.meta)
        assertEquals("Cozy winter getaway in Southern Brazil.", response.description)
        verify(exactly = 0) { descriptionGenerator.generate(any(), any()) }
    }

    @Test
    fun `should generate description via AI port when description is null or blank`() {
        val generatedText = "Generated AI travel summary for Patagonia."
        val request =
            DestinationFixture.createRequest(
                name = "  Patagonia  ",
                description = "   ",
            )
        every { descriptionGenerator.generate("Patagonia") } returns generatedText
        every { repository.save(any()) } answers {
            firstArg<Destination>().apply { id = 2L }
        }

        val response = service.create(request)

        assertEquals(2L, response.id)
        assertEquals("Patagonia", response.name)
        assertEquals(generatedText, response.description)
        verify(exactly = 1) { descriptionGenerator.generate("Patagonia") }
    }

    @Test
    fun `should patch only provided fields without overwriting existing values with null`() {
        val existing =
            DestinationFixture.entity(
                id = DestinationFixture.DEFAULT_ID,
                name = "Lisbon",
                price = BigDecimal("3500.00"),
                meta = "Atlantic viewpoints",
                description = "Historic hills, trams, and pastelarias.",
            )
        every { repository.findById(DestinationFixture.DEFAULT_ID) } returns Optional.of(existing)
        every { repository.saveAndFlush(existing) } returns existing

        val response =
            service.patch(
                id = DestinationFixture.DEFAULT_ID,
                request =
                DestinationFixture.patchRequest(
                    name = "Lisbon Coast",
                    price = null,
                    meta = null,
                    description = null,
                ),
            )

        assertEquals("Lisbon Coast", response.name)
        assertEquals(BigDecimal("3500.00"), response.price)
        assertEquals("Atlantic viewpoints", response.meta)
        assertEquals("Historic hills, trams, and pastelarias.", response.description)
    }

    @Test
    fun `should replace all mutable fields on put`() {
        val existing = DestinationFixture.entity(id = DestinationFixture.DEFAULT_ID)
        val putRequest =
            DestinationFixture.putRequest(
                name = " Cusco ",
                price = BigDecimal("2999.9"),
                meta = "   ",
                description = " Gateway to the Sacred Valley and Machu Picchu. ",
            )
        every { repository.findById(DestinationFixture.DEFAULT_ID) } returns Optional.of(existing)
        every { repository.saveAndFlush(existing) } returns existing

        val response = service.replace(DestinationFixture.DEFAULT_ID, putRequest)

        assertEquals("Cusco", response.name)
        assertEquals(BigDecimal("2999.90"), response.price)
        assertNull(response.meta)
        assertEquals("Gateway to the Sacred Valley and Machu Picchu.", response.description)
    }

    @Test
    fun `should list destinations filtering by name and bounding max page size`() {
        val destination = DestinationFixture.entity(id = DestinationFixture.DEFAULT_ID, name = "Noronha")
        val pageableSlot = slot<Pageable>()
        every {
            repository.findByNameContainingIgnoreCase("Noronha", capture(pageableSlot))
        } returns PageImpl(listOf(destination))

        val oversizedRequest = PageRequest.of(0, 100)
        val result = service.list("  Noronha  ", oversizedRequest)

        assertEquals(1, result.totalElements)
        assertEquals("Noronha", result.content.first().name)
        assertEquals(DestinationService.MAX_PAGE_SIZE, pageableSlot.captured.pageSize)
    }

    @Test
    fun `should delete existing destination by id`() {
        val existing = DestinationFixture.entity(id = DestinationFixture.DEFAULT_ID)
        every { repository.findById(DestinationFixture.DEFAULT_ID) } returns Optional.of(existing)
        every { repository.delete(existing) } just runs

        service.deleteById(DestinationFixture.DEFAULT_ID)

        verify(exactly = 1) { repository.delete(existing) }
    }

    @Test
    fun `should throw DestinationNotFoundException when destination does not exist`() {
        val missingId = 999L
        every { repository.findById(missingId) } returns Optional.empty()

        assertThrows(DestinationNotFoundException::class.java) {
            service.getById(missingId)
        }
        assertThrows(DestinationNotFoundException::class.java) {
            service.patch(missingId, DestinationFixture.patchRequest(name = "Updated"))
        }
        assertThrows(DestinationNotFoundException::class.java) {
            service.deleteById(missingId)
        }
    }
}
