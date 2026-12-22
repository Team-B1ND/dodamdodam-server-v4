package com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.data

data class InternalIntrospectResponse(
    val active: Boolean,
    val userPublicId: String? = null,
    val clientId: String? = null,
    val scopes: List<String>? = null,
    val innerToken: String? = null,
    val expiresAt: Long? = null,
)
