package br.com.ocartaxo.komilles.infra.ai

import br.com.ocartaxo.komilles.infra.config.OpenAiProperties
import io.github.resilience4j.spring6.circuitbreaker.configure.CircuitBreakerConfigurationProperties
import io.github.resilience4j.spring6.retry.configure.RetryConfigurationProperties
import org.springframework.beans.factory.config.BeanPostProcessor
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.PriorityOrdered
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient

@Configuration
class OpenAiConfig {
    @Bean(OPENAI_REST_CLIENT)
    fun openAiRestClient(restClientBuilder: RestClient.Builder, properties: OpenAiProperties): RestClient {
        val httpClient =
            HttpClient
                .newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout)
                .build()
        val requestFactory =
            JdkClientHttpRequestFactory(httpClient).apply {
                setReadTimeout(properties.readTimeout)
            }

        val builder =
            restClientBuilder
                .clone()
                .baseUrl(properties.baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)

        val trimmedKey = properties.apiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer $trimmedKey")
        }

        return builder.build()
    }

    companion object {
        const val OPENAI_REST_CLIENT = "openAiRestClient"
        private const val CIRCUIT_BREAKER_ASPECT_ORDER = 1
        private const val RETRY_ASPECT_ORDER = 2

        @Bean
        @JvmStatic
        fun resilienceAspectOrderPostProcessor(): BeanPostProcessor = object : BeanPostProcessor, PriorityOrdered {
            override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE

            override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
                if (bean is CircuitBreakerConfigurationProperties) {
                    bean.circuitBreakerAspectOrder = CIRCUIT_BREAKER_ASPECT_ORDER
                } else if (bean is RetryConfigurationProperties) {
                    bean.retryAspectOrder = RETRY_ASPECT_ORDER
                }
                return bean
            }
        }
    }
}
