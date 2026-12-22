package com.b1nd.dodamdodam.oauth.presentation.internal

import com.b1nd.dodamdodam.oauth.application.data.response.InternalIntrospectResponse
import com.b1nd.dodamdodam.oauth.application.usecase.OauthTokenUseCase
import org.springframework.http.HttpHeaders
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/internal/tokens")
class InternalTokenController(
    private val tokenUseCase: OauthTokenUseCase,
) {

    @PostMapping("/introspect")
    suspend fun introspect(
        @RequestHeader(HttpHeaders.AUTHORIZATION) authorization: String,
    ): InternalIntrospectResponse {
        val token = authorization.takeIf { it.startsWith(BEARER_PREFIX) }
            ?.removePrefix(BEARER_PREFIX)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return InternalIntrospectResponse(active = false)
        return tokenUseCase.introspectInternal(token)
    }

    companion object {
        private const val BEARER_PREFIX = "Bearer "
    }
}
