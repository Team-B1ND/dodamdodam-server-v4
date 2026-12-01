package com.b1nd.dodamdodam.gateway.infrastructure.gateway.filter

import org.springframework.cloud.gateway.filter.GatewayFilterChain
import org.springframework.cloud.gateway.filter.GlobalFilter
import org.springframework.core.Ordered
import org.springframework.http.HttpStatus
import org.springframework.http.server.PathContainer
import org.springframework.stereotype.Component
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono

@Component
class InternalPathBlockFilter : GlobalFilter, Ordered {

    override fun getOrder(): Int = Ordered.HIGHEST_PRECEDENCE

    override fun filter(exchange: ServerWebExchange, chain: GatewayFilterChain): Mono<Void> {
        val blocked = exchange.request.path.elements()
            .filterIsInstance<PathContainer.PathSegment>()
            .any { it.valueToMatch().equals(INTERNAL_SEGMENT, ignoreCase = true) }

        if (blocked) {
            exchange.response.statusCode = HttpStatus.NOT_FOUND
            return exchange.response.setComplete()
        }
        return chain.filter(exchange)
    }

    companion object {
        private const val INTERNAL_SEGMENT = "internal"
    }
}
