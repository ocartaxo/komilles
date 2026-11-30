package br.com.ocartaxo.komilles

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class KoMillesApplication

fun main(args: Array<String>) {
    runApplication<KoMillesApplication>(*args)
}
