package com.piggymetrics.notification.service.security;

import org.springframework.security.oauth2.client.DefaultOAuth2ClientContext;
import org.springframework.security.oauth2.client.OAuth2ClientContext;
import org.springframework.security.oauth2.client.token.grant.client.ClientCredentialsAccessTokenProvider;
import org.springframework.security.oauth2.client.token.grant.client.ClientCredentialsResourceDetails;
import org.springframework.security.oauth2.common.OAuth2AccessToken;

import feign.RequestInterceptor;
import feign.RequestTemplate;

/**
 * Adds a client-credentials bearer token to outgoing Feign calls.
 * Replaces {@code OAuth2FeignRequestInterceptor} from Spring Cloud Security, which is not part of Spring Cloud 2021.0.x.
 * Same behaviour: the token is fetched on first use, cached, and fetched again once it has expired.
 */
public class ClientCredentialsFeignInterceptor implements RequestInterceptor {

	private static final String AUTHORIZATION = "Authorization";

	private final OAuth2ClientContext clientContext = new DefaultOAuth2ClientContext();
	private final ClientCredentialsAccessTokenProvider tokenProvider = new ClientCredentialsAccessTokenProvider();
	private final ClientCredentialsResourceDetails resource;

	public ClientCredentialsFeignInterceptor(ClientCredentialsResourceDetails resource) {
		this.resource = resource;
	}

	@Override
	public void apply(RequestTemplate template) {
		if (template.headers().containsKey(AUTHORIZATION)) {
			return;
		}
		template.header(AUTHORIZATION, OAuth2AccessToken.BEARER_TYPE + " " + getToken().getValue());
	}

	private synchronized OAuth2AccessToken getToken() {
		OAuth2AccessToken token = clientContext.getAccessToken();
		if (token == null || token.isExpired()) {
			token = tokenProvider.obtainAccessToken(resource, clientContext.getAccessTokenRequest());
			clientContext.setAccessToken(token);
		}
		return token;
	}
}
