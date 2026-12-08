package com.piggymetrics.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;

public class NoSecretClientAuthenticationProviderTest {

	private static final RegisteredClient PUBLIC = RegisteredClient.withId("1").clientId("browser")
			.clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
			.authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN).scope("ui").build();
	private static final RegisteredClient CONFIDENTIAL = RegisteredClient.withId("2").clientId("service")
			.clientSecret("{noop}x").clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS).scope("server").build();

	private final NoSecretClientAuthenticationProvider provider =
			new NoSecretClientAuthenticationProvider(new InMemoryRegisteredClientRepository(PUBLIC, CONFIDENTIAL));

	private static OAuth2ClientAuthenticationToken request(String id, ClientAuthenticationMethod method, String grantType) {
		return new OAuth2ClientAuthenticationToken(id, method, null, Map.of("grant_type", grantType));
	}

	@Test
	public void authenticatesThePublicClientForThePasswordGrant() {
		OAuth2ClientAuthenticationToken result = (OAuth2ClientAuthenticationToken) provider
				.authenticate(request("browser", ClientAuthenticationMethod.NONE, "password"));
		assertTrue(result.isAuthenticated());
		assertEquals("browser", result.getRegisteredClient().getClientId());
	}

	@Test
	public void leavesTheAuthorizationCodeFlowToThePkceProvider() {
		assertNull(provider.authenticate(request("browser", ClientAuthenticationMethod.NONE, "authorization_code")));
	}

	@Test
	public void ignoresOtherAuthenticationMethods() {
		assertNull(provider.authenticate(request("service", ClientAuthenticationMethod.CLIENT_SECRET_BASIC, "client_credentials")));
	}

	@Test
	public void rejectsAnUnknownClient() {
		assertThrows(OAuth2AuthenticationException.class,
				() -> provider.authenticate(request("nobody", ClientAuthenticationMethod.NONE, "password")));
	}

	@Test
	public void rejectsAClientThatIsNotRegisteredWithoutSecret() {
		assertThrows(OAuth2AuthenticationException.class,
				() -> provider.authenticate(request("service", ClientAuthenticationMethod.NONE, "password")));
	}
}
