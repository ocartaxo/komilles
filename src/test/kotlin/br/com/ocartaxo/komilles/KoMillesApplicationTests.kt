package br.com.ocartaxo.komilles

import br.com.ocartaxo.komilles.support.IntegrationTestSupport
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KoMillesApplicationTests : IntegrationTestSupport() {
    @Test
    fun contextLoads() {
        assertTrue(postgresContainer.isRunning)
    }
}
