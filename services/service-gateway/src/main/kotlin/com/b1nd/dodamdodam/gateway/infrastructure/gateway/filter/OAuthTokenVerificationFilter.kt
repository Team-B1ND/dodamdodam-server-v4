package com.b1nd.dodamdodam.gateway.infrastructure.gateway.filter

import com.b1nd.dodamdodam.gateway.domain.oauth.repository.OAuthIntrospectionCacheRepository
import com.b1nd.dodamdodam.gateway.infrastructure.gateway.filter.data.OAuthClaims
import com.b1nd.dodamdodam.gateway.infrastructure.gateway.properties.OAuthProperties
import com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.OAuthClient
import com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.data.InternalIntrospectResponse
import com.fasterxml.jackson.databind.ObjectMapper
import com.nimbusds.jwt.SignedJWT
import org.slf4j.LoggerFactory
import org.springframework.cloud.gateway.filter.GatewayFilterChain
import org.springframework.cloud.gateway.filter.GlobalFilter
import org.springframework.core.Ordered
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

@Component
class OAuthTokenVerificationFilter(
    private val properties: OAuthProperties,
    private val oauthClient: OAuthClient,
    private val cache: OAuthIntrospectionCacheRepository,
    private val objectMapper: ObjectMapper,
) : GlobalFilter, Ordered {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun getOrder(): Int = -1

    override fun filter(exchange: ServerWebExchange, chain: GatewayFilterChain): Mono<Void> {
        val path = exchange.request.uri.path

        if (properties.skipPaths.any { path.startsWith(it) }) return chain.filter(exchange)

        val token = exchange.extractBearerToken() ?: return chain.filter(exchange)

        if (!token.startsWith(properties.tokenPrefix)) {
            return if (isLegacyOAuthToken(token))
                exchange.respond(HttpStatus.UNAUTHORIZED)
            else
                chain.filter(exchange)
        }

        return resolveClaims(token)
            .map<Introspection> { Introspection.Active(it) }
            .defaultIfEmpty(Introspection.Inactive)
            .onErrorResume { e ->
                log.error("OAuth 토큰 검증에 실패했습니다: {}", e.message)
                Mono.just(Introspection.Unavailable)
            }
            .flatMap { result ->
                when (result) {
                    is Introspection.Active -> authorize(exchange, chain, path, result.claims)
                    Introspection.Inactive -> exchange.respond(HttpStatus.UNAUTHORIZED)
                    Introspection.Unavailable -> exchange.respond(HttpStatus.SERVICE_UNAVAILABLE)
                }
            }
    }

    private fun authorize(exchange: ServerWebExchange, chain: GatewayFilterChain, path: String, claims: OAuthClaims): Mono<Void> {
        val required = resolveRequiredScope(path, exchange.request.method)
        if (required == null || required !in claims.scopes) {
            return exchange.respond(HttpStatus.FORBIDDEN)
        }

        val decorated = exchange.decorateHeaders(
            HttpHeaders.AUTHORIZATION to "Bearer ${claims.innerToken}",
            "X-OAuth-Scope" to claims.scopes.joinToString(" "),
            "X-OAuth-Client-Id" to claims.clientId,
        )

        return chain.filter(exchange.mutate().request(decorated).build())
    }

    private fun resolveClaims(token: String): Mono<OAuthClaims> {
        val key = sha256(token)
        return cache.get(key)
            .map { objectMapper.readValue(it, OAuthClaims::class.java) }
            .switchIfEmpty(Mono.defer { introspect(token, key) })
    }

    private fun introspect(token: String, key: String): Mono<OAuthClaims> =
        oauthClient.introspect(token)
            .filter { it.active && !it.innerToken.isNullOrBlank() && it.expiresAt.isFuture() }
            .flatMap { response ->
                val claims = response.toClaims()
                val ttl = cacheTtl(response.expiresAt)
                if (ttl.isZero || ttl.isNegative) {
                    Mono.just(claims)
                } else {
                    cache.set(key, objectMapper.writeValueAsString(claims), ttl).thenReturn(claims)
                }
            }

    private fun InternalIntrospectResponse.toClaims() = OAuthClaims(
        innerToken = innerToken!!,
        clientId = clientId.orEmpty(),
        scopes = scopes.orEmpty().toSet(),
    )

    private fun Long?.isFuture(): Boolean = this != null && Instant.ofEpochSecond(this).isAfter(Instant.now())

    private fun cacheTtl(expiresAt: Long?): Duration {
        val configured = properties.introspectionCacheTtl
        val remaining = expiresAt?.let { Duration.between(Instant.now(), Instant.ofEpochSecond(it)) } ?: return configured
        return if (remaining < configured) remaining else configured
    }

    private fun resolveRequiredScope(path: String, method: HttpMethod?): String? {
        val rule = properties.scopeRules.find { path.startsWith(it.path) } ?: return null
        return if (method in WRITE_METHODS) (rule.write ?: rule.read) else rule.read
    }

    private fun isLegacyOAuthToken(token: String): Boolean =
        try {
            SignedJWT.parse(token).header.keyID.orEmpty().startsWith(properties.legacyKidPrefix)
        } catch (_: Exception) {
            false
        }

    private fun sha256(token: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun ServerWebExchange.respond(status: HttpStatus): Mono<Void> {
        response.statusCode = status
        return response.setComplete()
    }

    private sealed interface Introspection {
        data class Active(val claims: OAuthClaims) : Introspection
        data object Inactive : Introspection
        data object Unavailable : Introspection
    }

    companion object {
        private val WRITE_METHODS = setOf(HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE, HttpMethod.PATCH)
    }
}
