package com.piggymetrics.auth.config;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;

/** Turns a {@code grant_type=password} request at the token endpoint into a {@link PasswordGrantAuthenticationToken}. */
public class PasswordGrantAuthenticationConverter implements AuthenticationConverter {

	// removed from OAuth2ParameterNames in Spring Security 7 (the password grant is gone from OAuth 2.1)
	private static final String USERNAME = "username";
	private static final String PASSWORD = "password";

	@Override
	public Authentication convert(HttpServletRequest request) {
		if (!HttpMethod.POST.matches(request.getMethod())
				|| !PasswordGrantAuthenticationToken.PASSWORD.getValue().equals(request.getParameter(OAuth2ParameterNames.GRANT_TYPE))) {
			return null;
		}
		String username = single(request, USERNAME);
		String password = single(request, PASSWORD);
		String scope = request.getParameter(OAuth2ParameterNames.SCOPE);
		Set<String> scopes = StringUtils.hasText(scope)
				? new LinkedHashSet<>(Arrays.asList(StringUtils.delimitedListToStringArray(scope, " ")))
				: Set.of();

		Map<String, Object> additional = new LinkedHashMap<>();
		request.getParameterMap().forEach((key, values) -> {
			if (!key.equals(OAuth2ParameterNames.GRANT_TYPE) && !key.equals(PASSWORD)
					&& !key.equals(OAuth2ParameterNames.SCOPE)) {
				additional.put(key, values[0]);
			}
		});
		Authentication clientPrincipal = SecurityContextHolder.getContext().getAuthentication();
		return new PasswordGrantAuthenticationToken(clientPrincipal, username, password, scopes, additional);
	}

	private static String single(HttpServletRequest request, String name) {
		String[] values = request.getParameterValues(name);
		if (values == null || values.length != 1 || !StringUtils.hasText(values[0])) {
			throw new OAuth2AuthenticationException(new OAuth2Error(OAuth2ErrorCodes.INVALID_REQUEST,
					"Parameter " + name + " is required exactly once", null));
		}
		return values[0];
	}
}
