package com.b1nd.dodamdodam.oauth.application.data.response

import com.fasterxml.jackson.annotation.JsonInclude

@JsonInclude(JsonInclude.Include.NON_NULL)
data class InternalIntrospectResponse(
    val active: Boolean,
    val userPublicId: String? = null,
    val clientId: String? = null,
    val scopes: List<String>? = null,
    val innerToken: String? = null,
    val expiresAt: Long? = null,
)
