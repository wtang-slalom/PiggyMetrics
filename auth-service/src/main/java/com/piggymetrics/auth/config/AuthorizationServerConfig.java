package com.piggymetrics.auth.config;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.UUID;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.oauth2.server.authorization.token.DelegatingOAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2AccessTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2RefreshTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.piggymetrics.auth.service.security.MongoUserDetailsService;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Hop 2: replaces {@code @EnableAuthorizationServer} (spring-security-oauth2) with Spring Authorization Server.
 * Same clients, scopes and grants; the token endpoint stays at {@code /oauth/token}.
 * Access tokens are now signed JWTs (RSA key generated at start-up, like the old in-memory token store they do not
 * survive a restart); the resource services validate them against {@code /oauth2/jwks}.
 */
@Configuration
public class AuthorizationServerConfig {

	/** The old server's defaults: 12 h access tokens, 30 d refresh tokens. */
	private static final Duration ACCESS_TOKEN_TTL = Duration.ofHours(12);
	private static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	public SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http, AuthenticationManager userAuthenticationManager,
			OAuth2AuthorizationService authorizationService, OAuth2TokenGenerator<?> tokenGenerator,
			RegisteredClientRepository registeredClientRepository) throws Exception {
		OAuth2AuthorizationServerConfigurer configurer = new OAuth2AuthorizationServerConfigurer();
		http.securityMatcher(configurer.getEndpointsMatcher())
				.with(configurer, server -> server
						.clientAuthentication(client -> client
								.authenticationConverters(converters -> converters.add(0, new EmptySecretBasicAuthenticationConverter()))
								.authenticationProviders(providers -> providers.add(0, new NoSecretClientAuthenticationProvider(registeredClientRepository))))
						.tokenEndpoint(token -> token
						.accessTokenRequestConverter(new PasswordGrantAuthenticationConverter())
						.authenticationProvider(new PasswordGrantAuthenticationProvider(userAuthenticationManager,
								authorizationService, tokenGenerator))))
				.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
				.csrf(csrf -> csrf.ignoringRequestMatchers(configurer.getEndpointsMatcher()))
				.exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
		return http.build();
	}

	@Bean
	public AuthorizationServerSettings authorizationServerSettings() {
		return AuthorizationServerSettings.builder().tokenEndpoint("/oauth/token").build();
	}

	@Bean
	public AuthenticationManager userAuthenticationManager(MongoUserDetailsService userDetailsService) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(new BCryptPasswordEncoder());
		return new ProviderManager(provider);
	}

	@Bean
	public OAuth2AuthorizationService authorizationService() {
		return new InMemoryOAuth2AuthorizationService();
	}

	@Bean
	public RegisteredClientRepository registeredClientRepository(Environment env) {
		// TODO persist clients details (as in the original)
		return new InMemoryRegisteredClientRepository(
				client("browser", null, PasswordGrantAuthenticationToken.PASSWORD, "ui"),
				client("account-service", "{noop}" + env.getProperty("ACCOUNT_SERVICE_PASSWORD"), AuthorizationGrantType.CLIENT_CREDENTIALS, "server"),
				client("statistics-service", "{noop}" + env.getProperty("STATISTICS_SERVICE_PASSWORD"), AuthorizationGrantType.CLIENT_CREDENTIALS, "server"),
				client("notification-service", "{noop}" + env.getProperty("NOTIFICATION_SERVICE_PASSWORD"), AuthorizationGrantType.CLIENT_CREDENTIALS, "server"));
	}

	private static RegisteredClient client(String id, String secret, AuthorizationGrantType grant, String scope) {
		RegisteredClient.Builder builder = RegisteredClient.withId(UUID.nameUUIDFromBytes(id.getBytes()).toString())
				.clientId(id);
		if (secret == null) {
			// Hop 3: the "browser" client has an empty secret. Spring Security 7 no longer accepts an empty {noop} secret,
			// so it is a public client now (authentication method "none"; EmptySecretBasicAuthenticationConverter still
			// accepts the "browser:" Basic header the UI sends).
			builder.clientAuthenticationMethod(ClientAuthenticationMethod.NONE);
		} else {
			builder.clientSecret(secret)
					.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
					.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST);
		}
		return builder
				.authorizationGrantType(grant)
				.authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
				.scope(scope)
				.tokenSettings(TokenSettings.builder()
						.accessTokenTimeToLive(ACCESS_TOKEN_TTL)
						.refreshTokenTimeToLive(REFRESH_TOKEN_TTL)
						.reuseRefreshTokens(true)
						.build())
				.build();
	}

	@Bean
	public JWKSource<SecurityContext> jwkSource() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		KeyPair pair = generator.generateKeyPair();
		RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
				.privateKey((RSAPrivateKey) pair.getPrivate())
				.keyID(UUID.randomUUID().toString())
				.build();
		return new ImmutableJWKSet<>(new JWKSet(rsaKey));
	}

	@Bean
	public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
		return OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
	}

	@Bean
	public OAuth2TokenGenerator<?> tokenGenerator(JWKSource<SecurityContext> jwkSource) {
		JwtGenerator jwtGenerator = new JwtGenerator(new NimbusJwtEncoder(jwkSource));
		return new DelegatingOAuth2TokenGenerator(jwtGenerator, new OAuth2AccessTokenGenerator(), new OAuth2RefreshTokenGenerator());
	}
}
