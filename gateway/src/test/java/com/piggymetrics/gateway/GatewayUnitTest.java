package com.piggymetrics.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.web.reactive.server.WebTestClient;

import reactor.core.publisher.Mono;

/**
 * The gateway has little Java code; routing is covered by the end-to-end suite.
 * Hop 1: the Zuul filter-type test and the servlet MockMvc test were replaced by the equivalents below
 * (Spring Cloud Gateway is reactive).
 */
public class GatewayUnitTest {

	@Test
	public void customEndpointAnswersCustom() {
		WebTestClient.bindToController(new CustomController()).build()
				.get().uri("/custom")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("custom");
	}

	@Test
	public void preFilterRunsEarlyLogsTheRequestAndContinuesTheChain() {
		PreFilter filter = new PreFilter();
		assertEquals(1, filter.getOrder());

		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("http://localhost/accounts/current").build());
		GatewayFilterChain chain = mock(GatewayFilterChain.class);
		when(chain.filter(exchange)).thenReturn(Mono.empty());

		PrintStream original = System.out;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		System.setOut(new PrintStream(out));
		try {
			filter.filter(exchange, chain).block();
		} finally {
			System.setOut(original);
		}

		verify(chain).filter(exchange);
		assertTrue(out.toString().contains("Request Method : GET Request URL : http://localhost/accounts/current"));
	}
}
