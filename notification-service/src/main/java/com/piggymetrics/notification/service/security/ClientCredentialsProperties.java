package com.piggymetrics.notification.service.security;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The existing {@code security.oauth2.client.*} keys (client id and secret, token URI, scope) of this service. */
@ConfigurationProperties(prefix = "security.oauth2.client")
public class ClientCredentialsProperties {

	private String clientId;
	private String clientSecret;
	private String accessTokenUri;
	private List<String> scope = new ArrayList<>();

	public String getClientId() { return clientId; }
	public void setClientId(String clientId) { this.clientId = clientId; }
	public String getClientSecret() { return clientSecret; }
	public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
	public String getAccessTokenUri() { return accessTokenUri; }
	public void setAccessTokenUri(String accessTokenUri) { this.accessTokenUri = accessTokenUri; }
	public List<String> getScope() { return scope; }
	public void setScope(List<String> scope) { this.scope = scope; }
}
