package com.b1nd.dodamdodam.gateway.infrastructure.gateway.filter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.cloud.gateway.filter.GatewayFilterChain
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.mock.http.server.reactive.MockServerHttpRequest
import org.springframework.mock.web.server.MockServerWebExchange
import reactor.core.publisher.Mono
import java.net.URI

class InternalPathBlockFilterTest {

    private val filter = InternalPathBlockFilter()

    private fun send(path: String): Pair<HttpStatus?, Boolean> {
        val exchange = MockServerWebExchange.from(MockServerHttpRequest.method(HttpMethod.POST, URI.create("http://localhost$path")).build())
        var forwarded = false
        filter.filter(exchange, GatewayFilterChain { forwarded = true; Mono.empty() }).block()
        return (exchange.response.statusCode as HttpStatus?) to forwarded
    }

    @Test
    fun `외부에서 OAuth 내부 조회 경로로 요청하면 404다`() {
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/internal/tokens/introspect"))
    }

    @Test
    fun `외부에서 클라이언트 검증 내부 경로로 요청하면 404다`() {
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/internal/clients/verify"))
    }

    @Test
    fun `대소문자를 바꿔도 내부 경로는 404다`() {
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/INTERNAL/tokens/introspect"))
    }

    @Test
    fun `경로 파라미터를 붙여 우회해도 내부 경로는 404다`() {
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/internal;a=b/tokens/introspect"))
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/internal;/tokens/introspect"))
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/INTERNAL;x=1/clients/verify"))
    }

    @Test
    fun `퍼센트 인코딩으로 우회해도 내부 경로는 404다`() {
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/%69nternal/tokens/introspect"))
        assertEquals(HttpStatus.NOT_FOUND to false, send("/oauth/%69nternal;a=b/tokens/introspect"))
    }

    @Test
    fun `internal이 이름 일부인 경로는 막지 않는다`() {
        val (status, forwarded) = send("/oauth/internals/guide")
        assertNull(status)
        assertEquals(true, forwarded)
    }

    @Test
    fun `일반 경로는 그대로 전달한다`() {
        val (status, forwarded) = send("/nightstudy/my")
        assertNull(status)
        assertEquals(true, forwarded)
    }
}
