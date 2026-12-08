package com.piggymetrics.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Hop 2: replaces {@code @EnableResourceServer}. Tokens are JWTs signed by the auth service and validated against
 * its JWK set ({@code spring.security.oauth2.resourceserver.jwt.jwk-set-uri}). Every request, the actuator included, needs a valid bearer token (as before).
 */
@Configuration
public class ResourceServerConfig {

	@Bean
	public SecurityFilterChain resourceServerSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(auth -> auth
				.anyRequest().authenticated())
				.csrf(AbstractHttpConfigurer::disable)
				.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
		return http.build();
	}
}
