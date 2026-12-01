package com.b1nd.dodamdodam.gateway.infrastructure.gateway.properties

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "app.oauth")
data class OAuthProperties(
    val tokenPrefix: String = "doa_",
    val legacyKidPrefix: String = "dodam-oauth-",
    val introspectionCacheTtl: Duration = Duration.ofSeconds(60),
    val skipPaths: List<String> = listOf("/oauth/token", "/oauth/authorize", "/.well-known/"),
    val scopeRules: List<ScopeRule> = emptyList(),
) {
    data class ScopeRule(
        val path: String,
        val read: String? = null,
        val write: String? = null,
    )
}
