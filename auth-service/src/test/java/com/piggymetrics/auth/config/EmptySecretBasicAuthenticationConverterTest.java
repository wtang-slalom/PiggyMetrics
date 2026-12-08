package com.piggymetrics.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;

/** The UI client logs in with Basic {@code browser:}; only that exact shape is handled here. */
class EmptySecretBasicAuthenticationConverterTest {

	private final EmptySecretBasicAuthenticationConverter converter = new EmptySecretBasicAuthenticationConverter();

	private static MockHttpServletRequest requestWith(String authorization) {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/oauth/token");
		request.setParameter("grant_type", "password");
		if (authorization != null) {
			request.addHeader("Authorization", authorization);
		}
		return request;
	}

	private static String basic(String credentials) {
		return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void acceptsClientIdWithEmptySecret() {
		Authentication authentication = converter.convert(requestWith(basic("browser:")));

		OAuth2ClientAuthenticationToken token = (OAuth2ClientAuthenticationToken) authentication;
		assertEquals("browser", token.getPrincipal());
		assertEquals("", token.getCredentials());
		assertEquals(ClientAuthenticationMethod.CLIENT_SECRET_BASIC, token.getClientAuthenticationMethod());
		assertEquals("password", token.getAdditionalParameters().get("grant_type"));
	}

	@Test
	void leavesRequestsWithASecretToTheStandardConverter() {
		assertNull(converter.convert(requestWith(basic("account-service:s3cret"))));
	}

	@Test
	void ignoresMissingBearerAndMalformedHeaders() {
		assertNull(converter.convert(requestWith(null)));
		assertNull(converter.convert(requestWith("Bearer abc")));
		assertNull(converter.convert(requestWith("Basic !!!not-base64!!!")));
		assertNull(converter.convert(requestWith(basic(":"))));
		assertNull(converter.convert(requestWith(basic("no-colon"))));
	}

	@Test
	void headerSchemeIsCaseInsensitive() {
		assertTrue(converter.convert(requestWith("basic " + Base64.getEncoder().encodeToString("browser:".getBytes(StandardCharsets.UTF_8))))
				instanceof OAuth2ClientAuthenticationToken);
	}
}
