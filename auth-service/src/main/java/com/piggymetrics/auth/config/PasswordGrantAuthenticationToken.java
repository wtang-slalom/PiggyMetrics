package com.piggymetrics.auth.config;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationGrantAuthenticationToken;

/**
 * Carrier for a {@code grant_type=password} token request. Spring Authorization Server has no password grant;
 * PiggyMetrics keeps it (deliberate deviation from OAuth 2.1) so the UI login and the REST contract do not change.
 */
public class PasswordGrantAuthenticationToken extends OAuth2AuthorizationGrantAuthenticationToken {

	public static final AuthorizationGrantType PASSWORD = new AuthorizationGrantType("password");

	private final String username;
	private final String password;
	private final Set<String> scopes;

	public PasswordGrantAuthenticationToken(Authentication clientPrincipal, String username, String password,
			Set<String> scopes, Map<String, Object> additionalParameters) {
		super(PASSWORD, clientPrincipal, additionalParameters);
		this.username = username;
		this.password = password;
		this.scopes = Collections.unmodifiableSet(new LinkedHashSet<>(scopes));
	}

	public String getUsername() {
		return username;
	}

	public String getPassword() {
		return password;
	}

	public Set<String> getScopes() {
		return scopes;
	}
}
