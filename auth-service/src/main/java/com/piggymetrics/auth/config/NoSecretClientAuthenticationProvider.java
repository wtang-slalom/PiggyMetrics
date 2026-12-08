package com.piggymetrics.auth.config;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

/**
 * Hop 3: authenticates the secret-less "browser" client (see {@link EmptySecretBasicAuthenticationConverter}).
 * Spring Security 7 rejects an empty client secret, and its own provider for clients without a secret demands PKCE on
 * every request, which the password grant does not have. This provider accepts a client that is registered with
 * authentication method {@code none} and is not trying the authorization-code flow (where PKCE stays mandatory, in
 * the standard provider). It is registered ahead of the standard ones.
 */
public class NoSecretClientAuthenticationProvider implements AuthenticationProvider {

	private final RegisteredClientRepository clients;

	public NoSecretClientAuthenticationProvider(RegisteredClientRepository clients) {
		this.clients = clients;
	}

	@Override
	public Authentication authenticate(Authentication authentication) throws AuthenticationException {
		OAuth2ClientAuthenticationToken request = (OAuth2ClientAuthenticationToken) authentication;
		if (!ClientAuthenticationMethod.NONE.equals(request.getClientAuthenticationMethod())
				|| AuthorizationGrantType.AUTHORIZATION_CODE.getValue()
						.equals(request.getAdditionalParameters().get("grant_type"))) {
			return null;   // not ours: leave it to the standard providers (PKCE)
		}
		RegisteredClient client = clients.findByClientId(request.getPrincipal().toString());
		if (client == null || !client.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.NONE)) {
			throw new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_CLIENT);
		}
		return new OAuth2ClientAuthenticationToken(client, ClientAuthenticationMethod.NONE, null);
	}

	@Override
	public boolean supports(Class<?> authentication) {
		return OAuth2ClientAuthenticationToken.class.isAssignableFrom(authentication);
	}
}
