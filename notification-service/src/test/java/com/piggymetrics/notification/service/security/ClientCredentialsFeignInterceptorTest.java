package com.piggymetrics.notification.service.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.security.oauth2.client.token.grant.client.ClientCredentialsResourceDetails;

import com.sun.net.httpserver.HttpServer;

import feign.RequestTemplate;

/**
 * Hop 1: this interceptor replaces {@code OAuth2FeignRequestInterceptor} (Spring Cloud Security, gone in 2021.0.x).
 * A local stub plays the auth server's token endpoint.
 */
public class ClientCredentialsFeignInterceptorTest {

	private HttpServer server;
	private final AtomicInteger tokenRequests = new AtomicInteger();
	private volatile int expiresIn = 3600;
	private ClientCredentialsFeignInterceptor interceptor;

	@Before
	public void startStubAuthServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/uaa/oauth/token", exchange -> {
			int n = tokenRequests.incrementAndGet();
			byte[] body = ("{\"access_token\":\"token-" + n + "\",\"token_type\":\"bearer\",\"expires_in\":" + expiresIn + "}")
					.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		});
		server.start();

		ClientCredentialsResourceDetails details = new ClientCredentialsResourceDetails();
		details.setAccessTokenUri("http://127.0.0.1:" + server.getAddress().getPort() + "/uaa/oauth/token");
		details.setClientId("notification-service");
		details.setClientSecret("unused");
		interceptor = new ClientCredentialsFeignInterceptor(details);
	}

	@After
	public void stopStubAuthServer() {
		server.stop(0);
	}

	@Test
	public void addsBearerTokenFromTheTokenEndpoint() {
		RequestTemplate template = new RequestTemplate();
		interceptor.apply(template);

		assertEquals("Bearer token-1", template.headers().get("Authorization").iterator().next());
	}

	@Test
	public void reusesTheTokenWhileItIsValid() {
		interceptor.apply(new RequestTemplate());
		RequestTemplate second = new RequestTemplate();
		interceptor.apply(second);

		assertEquals(1, tokenRequests.get());
		assertEquals("Bearer token-1", second.headers().get("Authorization").iterator().next());
	}

	@Test
	public void fetchesANewTokenOnceTheOldOneExpired() throws InterruptedException {
		expiresIn = 1;
		interceptor.apply(new RequestTemplate());
		Thread.sleep(1200);   // let the 1 s token expire
		RequestTemplate second = new RequestTemplate();
		interceptor.apply(second);

		assertEquals(2, tokenRequests.get());
		assertEquals("Bearer token-2", second.headers().get("Authorization").iterator().next());
	}

	@Test
	public void leavesAnExistingAuthorizationHeaderAlone() {
		RequestTemplate template = new RequestTemplate();
		template.header("Authorization", "Bearer caller-supplied");
		interceptor.apply(template);

		assertEquals(0, tokenRequests.get());
		assertEquals(1, template.headers().get("Authorization").size());
		assertTrue(template.headers().get("Authorization").contains("Bearer caller-supplied"));
	}
}
