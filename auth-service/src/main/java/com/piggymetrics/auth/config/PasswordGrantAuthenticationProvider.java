package com.piggymetrics.auth.config;

import java.security.Principal;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AccessTokenAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContextHolder;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

/**
 * Authenticates the user with the same {@link AuthenticationManager} the old server used (Mongo users, BCrypt),
 * then issues an access token and, if the client may, a refresh token. Authorizations are stored in the shared
 * {@link OAuth2AuthorizationService}, so the standard {@code refresh_token} grant works on them.
 */
public class PasswordGrantAuthenticationProvider implements AuthenticationProvider {

	private final AuthenticationManager userAuthenticationManager;
	private final OAuth2AuthorizationService authorizationService;
	private final OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator;

	public PasswordGrantAuthenticationProvider(AuthenticationManager userAuthenticationManager,
			OAuth2AuthorizationService authorizationService, OAuth2TokenGenerator<? extends OAuth2Token> tokenGenerator) {
		this.userAuthenticationManager = userAuthenticationManager;
		this.authorizationService = authorizationService;
		this.tokenGenerator = tokenGenerator;
	}

	@Override
	public Authentication authenticate(Authentication authentication) throws AuthenticationException {
		PasswordGrantAuthenticationToken request = (PasswordGrantAuthenticationToken) authentication;

		if (!(request.getPrincipal() instanceof OAuth2ClientAuthenticationToken clientPrincipal)
				|| !clientPrincipal.isAuthenticated()) {
			throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_CLIENT);
		}
		RegisteredClient client = clientPrincipal.getRegisteredClient();
		if (client == null || !client.getAuthorizationGrantTypes().contains(PasswordGrantAuthenticationToken.PASSWORD)) {
			throw new OAuth2AuthenticationException(OAuth2ErrorCodes.UNAUTHORIZED_CLIENT);
		}

		Set<String> scopes = request.getScopes().isEmpty() ? client.getScopes() : request.getScopes();
		if (!client.getScopes().containsAll(scopes)) {
			throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_SCOPE);
		}

		Authentication user;
		try {
			user = userAuthenticationManager.authenticate(
					new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
		} catch (AuthenticationException e) {
			throw new OAuth2AuthenticationException(new OAuth2Error(OAuth2ErrorCodes.INVALID_GRANT, "Bad credentials", null));
		}

		DefaultOAuth2TokenContext.Builder context = DefaultOAuth2TokenContext.builder()
				.registeredClient(client)
				.principal(user)
				.authorizationServerContext(AuthorizationServerContextHolder.getContext())
				.authorizedScopes(new LinkedHashSet<>(scopes))
				.authorizationGrantType(PasswordGrantAuthenticationToken.PASSWORD)
				.authorizationGrant(request);

		OAuth2Token generated = tokenGenerator.generate(context.tokenType(OAuth2TokenType.ACCESS_TOKEN).build());
		if (generated == null) {
			throw serverError("The token generator failed to generate the access token.");
		}
		OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, generated.getTokenValue(),
				generated.getIssuedAt(), generated.getExpiresAt(), scopes);

		OAuth2Authorization.Builder authorization = OAuth2Authorization.withRegisteredClient(client)
				.principalName(user.getName())
				.authorizationGrantType(PasswordGrantAuthenticationToken.PASSWORD)
				.authorizedScopes(new LinkedHashSet<>(scopes))
				.attribute(Principal.class.getName(), user);
		if (generated instanceof ClaimAccessor claims) {
			authorization.token(accessToken, metadata -> metadata.put(OAuth2Authorization.Token.CLAIMS_METADATA_NAME, claims.getClaims()));
		} else {
			authorization.accessToken(accessToken);
		}

		OAuth2RefreshToken refreshToken = null;
		if (client.getAuthorizationGrantTypes().contains(AuthorizationGrantType.REFRESH_TOKEN)) {
			OAuth2Token generatedRefresh = tokenGenerator.generate(context.tokenType(OAuth2TokenType.REFRESH_TOKEN).build());
			if (!(generatedRefresh instanceof OAuth2RefreshToken)) {
				throw serverError("The token generator failed to generate the refresh token.");
			}
			refreshToken = (OAuth2RefreshToken) generatedRefresh;
			authorization.refreshToken(refreshToken);
		}

		authorizationService.save(authorization.build());
		return new OAuth2AccessTokenAuthenticationToken(client, clientPrincipal, accessToken, refreshToken, Map.of());
	}

	@Override
	public boolean supports(Class<?> authentication) {
		return PasswordGrantAuthenticationToken.class.isAssignableFrom(authentication);
	}

	private static OAuth2AuthenticationException serverError(String description) {
		return new OAuth2AuthenticationException(new OAuth2Error(OAuth2ErrorCodes.SERVER_ERROR, description, null));
	}
}
