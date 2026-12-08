package com.piggymetrics.auth.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

/** The password grant that replaces the one spring-security-oauth2 had built in. */
class PasswordGrantAuthenticationProviderTest {

	private AuthenticationManager userManager;
	private OAuth2AuthorizationService authorizationService;
	private OAuth2TokenGenerator<OAuth2Token> tokenGenerator;
	private PasswordGrantAuthenticationProvider provider;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		userManager = mock(AuthenticationManager.class);
		authorizationService = mock(OAuth2AuthorizationService.class);
		tokenGenerator = mock(OAuth2TokenGenerator.class);
		provider = new PasswordGrantAuthenticationProvider(userManager, authorizationService, tokenGenerator);

		AuthorizationServerContextHolder.setContext(new AuthorizationServerContext() {
			@Override
			public String getIssuer() {
				return "http://localhost:5000/uaa";
			}

			@Override
			public AuthorizationServerSettings getAuthorizationServerSettings() {
				return AuthorizationServerSettings.builder().build();
			}
		});
		Instant now = Instant.now();
		when(tokenGenerator.generate(argThat((OAuth2TokenContext c) -> c != null && OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType()))))
				.thenReturn(new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "access-value", now, now.plusSeconds(3600)));
		when(tokenGenerator.generate(argThat((OAuth2TokenContext c) -> c != null && OAuth2TokenType.REFRESH_TOKEN.equals(c.getTokenType()))))
				.thenReturn(new OAuth2RefreshToken("refresh-value", now, now.plusSeconds(86400)));
	}

	@AfterEach
	void clearContext() {
		AuthorizationServerContextHolder.resetContext();
	}

	private static RegisteredClient client(AuthorizationGrantType... grants) {
		RegisteredClient.Builder builder = RegisteredClient.withId("1").clientId("browser").clientSecret("{noop}")
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).scope("ui");
		for (AuthorizationGrantType grant : grants) {
			builder.authorizationGrantType(grant);
		}
		return builder.build();
	}

	private static PasswordGrantAuthenticationToken request(RegisteredClient client, String... scopes) {
		OAuth2ClientAuthenticationToken clientPrincipal = new OAuth2ClientAuthenticationToken(client,
				ClientAuthenticationMethod.CLIENT_SECRET_BASIC, "");
		return new PasswordGrantAuthenticationToken(clientPrincipal, "alice", "secret12345", Set.of(scopes), Map.of());
	}

	private void userIsAuthentic() {
		when(userManager.authenticate(any())).thenReturn(UsernamePasswordAuthenticationToken.authenticated("alice", null, java.util.List.of()));
	}

	@Test
	void issuesAccessAndRefreshTokenAndStoresTheAuthorization() {
		userIsAuthentic();
		RegisteredClient client = client(PasswordGrantAuthenticationToken.PASSWORD, AuthorizationGrantType.REFRESH_TOKEN);

		OAuth2AccessTokenAuthenticationToken result = (OAuth2AccessTokenAuthenticationToken) provider.authenticate(request(client, "ui"));

		assertEquals("access-value", result.getAccessToken().getTokenValue());
		assertEquals(Set.of("ui"), result.getAccessToken().getScopes());
		assertNotNull(result.getRefreshToken());
		assertEquals("refresh-value", result.getRefreshToken().getTokenValue());
		verify(authorizationService).save(argThat((OAuth2Authorization a) -> "alice".equals(a.getPrincipalName())
				&& PasswordGrantAuthenticationToken.PASSWORD.equals(a.getAuthorizationGrantType())
				&& a.getRefreshToken() != null));
	}

	@Test
	void defaultsToTheClientsScopesAndSkipsTheRefreshTokenWhenTheClientHasNoRefreshGrant() {
		userIsAuthentic();
		RegisteredClient client = client(PasswordGrantAuthenticationToken.PASSWORD);

		OAuth2AccessTokenAuthenticationToken result = (OAuth2AccessTokenAuthenticationToken) provider.authenticate(request(client));

		assertEquals(Set.of("ui"), result.getAccessToken().getScopes());
		assertTrue(result.getRefreshToken() == null);
	}

	@Test
	void wrongPasswordIsInvalidGrant() {
		when(userManager.authenticate(any())).thenThrow(new BadCredentialsException("nope"));
		RegisteredClient client = client(PasswordGrantAuthenticationToken.PASSWORD);

		OAuth2AuthenticationException e = assertThrows(OAuth2AuthenticationException.class, () -> provider.authenticate(request(client, "ui")));

		assertEquals(OAuth2ErrorCodes.INVALID_GRANT, e.getError().getErrorCode());
		verify(authorizationService, never()).save(any());
	}

	@Test
	void clientWithoutPasswordGrantIsUnauthorized() {
		RegisteredClient client = client(AuthorizationGrantType.CLIENT_CREDENTIALS);

		OAuth2AuthenticationException e = assertThrows(OAuth2AuthenticationException.class, () -> provider.authenticate(request(client, "ui")));

		assertEquals(OAuth2ErrorCodes.UNAUTHORIZED_CLIENT, e.getError().getErrorCode());
		verify(userManager, never()).authenticate(any(Authentication.class));
	}

	@Test
	void scopeOutsideTheClientsScopesIsRejected() {
		RegisteredClient client = client(PasswordGrantAuthenticationToken.PASSWORD);

		OAuth2AuthenticationException e = assertThrows(OAuth2AuthenticationException.class, () -> provider.authenticate(request(client, "server")));

		assertEquals(OAuth2ErrorCodes.INVALID_SCOPE, e.getError().getErrorCode());
	}

	@Test
	void supportsOnlyThePasswordGrantToken() {
		assertTrue(provider.supports(PasswordGrantAuthenticationToken.class));
		assertTrue(!provider.supports(UsernamePasswordAuthenticationToken.class));
	}
}
