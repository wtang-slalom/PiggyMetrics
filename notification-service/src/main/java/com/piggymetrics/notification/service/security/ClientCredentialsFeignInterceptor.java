package com.piggymetrics.notification.service.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

import java.time.Duration;

import feign.RequestInterceptor;
import feign.RequestTemplate;

/**
 * Adds a client-credentials bearer token to outgoing Feign calls.
 * Hop 2: built on Spring Security's {@link OAuth2AuthorizedClientManager} instead of spring-security-oauth2.
 * Same behaviour: the token is fetched on first use, cached, and fetched again once it has expired.
 */
public class ClientCredentialsFeignInterceptor implements RequestInterceptor {

	private static final String AUTHORIZATION = "Authorization";
	private static final String REGISTRATION_ID = "piggymetrics";

	private final ClientCredentialsProperties properties;
	private OAuth2AuthorizedClientManager clientManager;

	public ClientCredentialsFeignInterceptor(ClientCredentialsProperties properties) {
		this.properties = properties;
	}

	/** Built on first use, so a service without client settings (for example in a test) still starts. */
	private OAuth2AuthorizedClientManager clientManager() {
		if (clientManager == null) {
			ClientRegistration registration = ClientRegistration.withRegistrationId(REGISTRATION_ID)
					.clientId(properties.getClientId())
					.clientSecret(properties.getClientSecret())
					.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
					.authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
					.scope(properties.getScope())
					.tokenUri(properties.getAccessTokenUri())
					.build();
			InMemoryClientRegistrationRepository registrations = new InMemoryClientRegistrationRepository(registration);
			AuthorizedClientServiceOAuth2AuthorizedClientManager manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(
					registrations, new InMemoryOAuth2AuthorizedClientService(registrations));
			manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
					.clientCredentials(cc -> cc.clockSkew(Duration.ZERO)).build());
			clientManager = manager;
		}
		return clientManager;
	}

	@Override
	public void apply(RequestTemplate template) {
		if (template.headers().containsKey(AUTHORIZATION)) {
			return;
		}
		template.header(AUTHORIZATION, "Bearer " + getToken());
	}

	private synchronized String getToken() {
		// the manager caches per principal name; there is no user in a service-to-service call
		OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest.withClientRegistrationId(REGISTRATION_ID)
				.principal(new AnonymousAuthenticationToken("piggymetrics", properties.getClientId(), AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")))
				.build();
		OAuth2AuthorizedClient client = clientManager().authorize(request);
		if (client == null) {
			throw new IllegalStateException("No access token could be obtained for client " + properties.getClientId());
		}
		return client.getAccessToken().getTokenValue();
	}
}
