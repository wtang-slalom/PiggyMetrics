package com.piggymetrics.auth.config;

import java.nio.charset.StandardCharsets;
import java.net.URLDecoder;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationConverter;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The UI client {@code browser} has always logged in with HTTP Basic {@code browser:} (empty secret).
 * Spring Authorization Server's own Basic converter rejects an empty secret, so this converter, tried first,
 * accepts exactly that shape and hands the client over to the normal secret check. Any other header is left
 * to the standard converters.
 */
public class EmptySecretBasicAuthenticationConverter implements AuthenticationConverter {

	@Override
	public Authentication convert(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
			return null;
		}
		String credentials;
		try {
			credentials = new String(Base64.getDecoder().decode(header.substring(6).trim()), StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return null;
		}
		int colon = credentials.indexOf(':');
		if (colon <= 0 || colon != credentials.length() - 1) {
			return null;   // only "<client id>:" with an empty secret
		}
		String clientId = URLDecoder.decode(credentials.substring(0, colon), StandardCharsets.UTF_8);

		Map<String, Object> parameters = new LinkedHashMap<>();
		request.getParameterMap().forEach((key, values) -> parameters.put(key, values[0]));
		return new OAuth2ClientAuthenticationToken(clientId, ClientAuthenticationMethod.CLIENT_SECRET_BASIC, "", parameters);
	}
}
