package br.com.ocartaxo.komilles.infra.openapi

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Contact
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.info.License
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {
    @Bean
    fun customOpenApi(): OpenAPI =
        OpenAPI()
            .info(
                Info()
                    .title("KoMilles API")
                    .version("v1")
                    .description(
                        "Production REST API for managing travel destinations, visitor reviews, " +
                            "presigned photo uploads, and AI-assisted destination descriptions.",
                    ).contact(
                        Contact()
                            .name("Otávio Cartaxo")
                            .email("oacartaxo@gmail.com")
                            .url("https://github.com/ocartaxo/komilles"),
                    ).license(
                        License()
                            .name("MIT License")
                            .url("https://opensource.org/licenses/MIT"),
                    ),
            ).components(
                Components()
                    .addSecuritySchemes(
                        BEARER_SECURITY_SCHEME,
                        SecurityScheme()
                            .name(BEARER_SECURITY_SCHEME)
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT")
                            .description("Provide a valid OAuth2/JWT Bearer token for write operations."),
                    ),
            )

    companion object {
        const val BEARER_SECURITY_SCHEME = "bearerAuth"
    }
}
