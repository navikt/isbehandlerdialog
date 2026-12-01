package no.nav.syfo.infrastructure.client

import com.fasterxml.jackson.core.StreamReadConstraints
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.apache5.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.jackson.*
import no.nav.syfo.util.*
import org.apache.hc.client5.http.impl.routing.SystemDefaultRoutePlanner
import java.net.ProxySelector

private const val VEDLEGG_MAX_STRING_LENGTH = 30 * 1024 * 1024

val commonConfig: HttpClientConfig<out HttpClientEngineConfig>.() -> Unit = {
    install(ContentNegotiation) {
        jackson { configure() }
    }
    retryConfig()
}

private val vedleggConfig: HttpClientConfig<out HttpClientEngineConfig>.() -> Unit = {
    install(ContentNegotiation) {
        jackson {
            configure()
            factory.setStreamReadConstraints(
                StreamReadConstraints.builder().maxStringLength(VEDLEGG_MAX_STRING_LENGTH).build(),
            )
        }
    }
    retryConfig()
}

private fun HttpClientConfig<out HttpClientEngineConfig>.retryConfig() {
    install(HttpRequestRetry) {
        retryOnExceptionIf(2) { _, cause ->
            cause !is ClientRequestException
        }
        constantDelay(500L)
    }
    expectSuccess = true
}

val proxyConfig: HttpClientConfig<Apache5EngineConfig>.() -> Unit = {
    this.commonConfig()
    engine {
        customizeClient {
            setRoutePlanner(SystemDefaultRoutePlanner(ProxySelector.getDefault()))
        }
    }
}

fun httpClientDefault() = HttpClient(Apache5, commonConfig)
fun httpClientProxy() = HttpClient(Apache5, proxyConfig)
fun httpClientVedlegg() = HttpClient(Apache5, vedleggConfig)
