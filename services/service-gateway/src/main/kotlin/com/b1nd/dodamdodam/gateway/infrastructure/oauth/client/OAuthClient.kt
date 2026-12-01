package com.b1nd.dodamdodam.gateway.infrastructure.oauth.client

import com.b1nd.dodamdodam.gateway.infrastructure.gateway.properties.OpenApiProperties
import com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.data.InternalIntrospectResponse
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.bodyToMono
import reactor.core.publisher.Mono

@Component
class OAuthClient(
    webClientBuilder: WebClient.Builder,
    properties: OpenApiProperties,
) {
    private val webClient = webClientBuilder.baseUrl(properties.oauthServiceUrl).build()

    fun introspect(token: String): Mono<InternalIntrospectResponse> =
        webClient.post()
            .uri("/internal/tokens/introspect")
            .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            .retrieve()
            .bodyToMono<InternalIntrospectResponse>()
}
