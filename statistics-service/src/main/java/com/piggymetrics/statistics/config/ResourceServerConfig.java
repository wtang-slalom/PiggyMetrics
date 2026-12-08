package com.piggymetrics.statistics.config;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Hop 2: replaces {@code @EnableResourceServer}. Tokens are JWTs signed by the auth service and validated against
 * its JWK set ({@code spring.security.oauth2.resourceserver.jwt.jwk-set-uri}). /health and /info are open (as in Boot 1.5); everything else needs a valid bearer token.
 */
@Configuration
public class ResourceServerConfig {

	@Bean
	public SecurityFilterChain resourceServerSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(auth -> auth
				// Spring Security 6 also secures the error dispatch; without this a validation error (400) on an open endpoint becomes 401
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers("/health", "/info").permitAll()
				.anyRequest().authenticated())
				.csrf(AbstractHttpConfigurer::disable)
				.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
		return http.build();
	}
}
