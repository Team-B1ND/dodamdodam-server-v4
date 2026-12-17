package com.b1nd.dodamdodam.gateway.infrastructure.gateway.filter

import com.b1nd.dodamdodam.gateway.domain.oauth.repository.OAuthIntrospectionCacheRepository
import com.b1nd.dodamdodam.gateway.infrastructure.gateway.properties.OAuthProperties
import com.b1nd.dodamdodam.gateway.infrastructure.gateway.properties.OpenApiProperties
import com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.OAuthClient
import com.b1nd.dodamdodam.gateway.infrastructure.oauth.client.data.InternalIntrospectResponse
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.cloud.gateway.filter.GatewayFilterChain
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.ReactiveStringRedisTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.mock.http.server.reactive.MockServerHttpRequest
import org.springframework.mock.web.server.MockServerWebExchange
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono
import java.time.Duration
import java.time.Instant
import java.util.Base64

class OAuthTokenVerificationFilterTest {

    private val oauthServer = FakeOAuthClient()
    private val cache = FakeCacheRepository()
    private val filter = OAuthTokenVerificationFilter(
        properties = OAuthProperties(
            scopeRules = listOf(OAuthProperties.ScopeRule(path = "/nightstudy", read = "nightstudy:read", write = "nightstudy:write")),
        ),
        oauthClient = oauthServer,
        cache = cache,
        objectMapper = jacksonObjectMapper(),
    )

    private data class Result(val status: HttpStatus?, val forwardedAuthorization: String?, val forwarded: Boolean)

    private fun send(method: HttpMethod, path: String, authorization: String?): Result {
        val request = MockServerHttpRequest.method(method, path)
            .apply { authorization?.let { header(HttpHeaders.AUTHORIZATION, it) } }
            .build()
        val exchange = MockServerWebExchange.from(request)
        var forwarded = false
        var forwardedAuthorization: String? = null
        val chain = GatewayFilterChain { mutated ->
            forwarded = true
            forwardedAuthorization = mutated.request.headers.getFirst(HttpHeaders.AUTHORIZATION)
            Mono.empty()
        }
        filter.filter(exchange, chain).block()
        return Result(exchange.response.statusCode as HttpStatus?, forwardedAuthorization, forwarded)
    }

    private fun activeToken(token: String, scopes: List<String>, expiresInSeconds: Long = 3600) {
        oauthServer.tokens[token] = InternalIntrospectResponse(
            active = true,
            userPublicId = "user-1",
            clientId = "dodam_test",
            scopes = scopes,
            innerToken = "INNER-$token",
            expiresAt = Instant.now().plusSeconds(expiresInSeconds).epochSecond,
        )
    }

    @Test
    fun `scope가 맞는 OAuth 토큰은 내부 토큰으로 바꿔 전달한다`() {
        activeToken("doa_valid", listOf("nightstudy:read"))

        val result = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_valid")

        assertTrue(result.forwarded)
        assertNull(result.status)
        assertEquals("Bearer INNER-doa_valid", result.forwardedAuthorization)
    }

    @Test
    fun `읽기 scope만 있는 토큰으로 쓰기 요청을 하면 403이다`() {
        activeToken("doa_valid", listOf("nightstudy:read"))

        val result = send(HttpMethod.POST, "/nightstudy/apply", "Bearer doa_valid")

        assertEquals(HttpStatus.FORBIDDEN, result.status)
        assertEquals(false, result.forwarded)
    }

    @Test
    fun `scope 규칙이 없는 경로에 OAuth 토큰으로 접근하면 403이다`() {
        activeToken("doa_valid", listOf("nightstudy:read", "nightstudy:write", "profile:read"))

        val result = send(HttpMethod.GET, "/user/me", "Bearer doa_valid")

        assertEquals(HttpStatus.FORBIDDEN, result.status)
        assertEquals(false, result.forwarded)
    }

    @Test
    fun `폐기되었거나 모르는 OAuth 토큰은 401이다`() {
        val result = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_unknown")

        assertEquals(HttpStatus.UNAUTHORIZED, result.status)
        assertEquals(false, result.forwarded)
    }

    @Test
    fun `active여도 만료 시각이 없거나 지났으면 401이고 캐시하지 않는다`() {
        oauthServer.tokens["doa_no_exp"] = InternalIntrospectResponse(
            active = true, userPublicId = "user-1", clientId = "dodam_test",
            scopes = listOf("nightstudy:read"), innerToken = "INNER-doa_no_exp", expiresAt = null,
        )
        activeToken("doa_past", listOf("nightstudy:read"), expiresInSeconds = -5)

        val noExp = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_no_exp")
        val past = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_past")

        assertEquals(HttpStatus.UNAUTHORIZED, noExp.status)
        assertEquals(HttpStatus.UNAUTHORIZED, past.status)
        assertEquals(false, noExp.forwarded || past.forwarded)
        assertTrue(cache.store.isEmpty())
    }

    @Test
    fun `active여도 내부 토큰이 없으면 401이다`() {
        oauthServer.tokens["doa_no_inner"] = InternalIntrospectResponse(
            active = true, userPublicId = "user-1", clientId = "dodam_test",
            scopes = listOf("nightstudy:read"), innerToken = null,
            expiresAt = Instant.now().plusSeconds(3600).epochSecond,
        )

        val result = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_no_inner")

        assertEquals(HttpStatus.UNAUTHORIZED, result.status)
        assertEquals(false, result.forwarded)
    }

    @Test
    fun `OAuth 서버가 응답하지 못하면 503이다`() {
        oauthServer.down = true

        val result = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_valid")

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, result.status)
        assertEquals(false, result.forwarded)
    }

    @Test
    fun `같은 토큰으로 다시 요청하면 OAuth 서버에 다시 묻지 않는다`() {
        activeToken("doa_valid", listOf("nightstudy:read"))

        send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_valid")
        val second = send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_valid")

        assertEquals(1, oauthServer.calls)
        assertEquals("Bearer INNER-doa_valid", second.forwardedAuthorization)
    }

    @Test
    fun `캐시 키에는 토큰 원문이 남지 않는다`() {
        activeToken("doa_valid", listOf("nightstudy:read"))

        send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_valid")

        assertEquals(1, cache.store.size)
        assertTrue(cache.store.keys.none { it.contains("doa_valid") })
        assertTrue(cache.store.values.none { it.contains("\"doa_valid\"") })
    }

    @Test
    fun `곧 만료되는 토큰은 남은 수명보다 오래 캐시하지 않는다`() {
        activeToken("doa_soon", listOf("nightstudy:read"), expiresInSeconds = 10)

        send(HttpMethod.GET, "/nightstudy/my", "Bearer doa_soon")

        assertTrue(cache.lastTtl!! <= Duration.ofSeconds(10), "ttl=${cache.lastTtl}")
    }

    @Test
    fun `기존 JWT 형식 OAuth 토큰은 401이다`() {
        val result = send(HttpMethod.GET, "/nightstudy/my", "Bearer ${jwt("""{"alg":"RS256","kid":"dodam-oauth-v1"}""")}")

        assertEquals(HttpStatus.UNAUTHORIZED, result.status)
        assertEquals(false, result.forwarded)
        assertEquals(0, oauthServer.calls)
    }

    @Test
    fun `일반 로그인 JWT는 손대지 않고 그대로 전달한다`() {
        val userJwt = jwt("""{"alg":"RS256","typ":"JWT"}""")

        val result = send(HttpMethod.GET, "/user/me", "Bearer $userJwt")

        assertTrue(result.forwarded)
        assertNull(result.status)
        assertEquals("Bearer $userJwt", result.forwardedAuthorization)
        assertEquals(0, oauthServer.calls)
    }

    @Test
    fun `토큰이 없는 요청은 그대로 전달한다`() {
        val result = send(HttpMethod.GET, "/user/me", null)

        assertTrue(result.forwarded)
        assertNull(result.status)
    }

    @Test
    fun `토큰 발급 경로는 OAuth 토큰 검사를 하지 않는다`() {
        val result = send(HttpMethod.POST, "/oauth/token", "Bearer doa_unknown")

        assertTrue(result.forwarded)
        assertEquals(0, oauthServer.calls)
    }

    private fun jwt(header: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val payload = """{"sub":"user-1","exp":${Instant.now().plusSeconds(3600).epochSecond}}"""
        return "${encoder.encodeToString(header.toByteArray())}.${encoder.encodeToString(payload.toByteArray())}.c2ln"
    }

    private class FakeOAuthClient : OAuthClient(WebClient.builder(), OpenApiProperties("http://unused")) {
        val tokens = mutableMapOf<String, InternalIntrospectResponse>()
        var calls = 0
        var down = false

        override fun introspect(token: String): Mono<InternalIntrospectResponse> {
            calls++
            if (down) return Mono.error(IllegalStateException("oauth down"))
            return Mono.just(tokens[token] ?: InternalIntrospectResponse(active = false))
        }
    }

    private class FakeCacheRepository : OAuthIntrospectionCacheRepository(ReactiveStringRedisTemplate(LettuceConnectionFactory())) {
        val store = mutableMapOf<String, String>()
        var lastTtl: Duration? = null

        override fun get(key: String): Mono<String> = Mono.justOrEmpty(store[key])

        override fun set(key: String, value: String, ttl: Duration): Mono<Boolean> {
            store[key] = value
            lastTtl = ttl
            return Mono.just(true)
        }
    }
}
