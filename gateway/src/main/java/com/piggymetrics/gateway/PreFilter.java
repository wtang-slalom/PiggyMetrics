package com.piggymetrics.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/** Logs every request before it is routed. Replaces the Zuul "pre" filter of the same name. */
public class PreFilter implements GlobalFilter, Ordered {

	@Override
	public int getOrder() {
		return 1;
	}

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		System.out.println("Request Method : " + exchange.getRequest().getMethod().name()
				+ " Request URL : " + exchange.getRequest().getURI());
		return chain.filter(exchange);
	}

}
