package com.piggymetrics.account;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import com.piggymetrics.account.service.security.ClientCredentialsFeignInterceptor;
import com.piggymetrics.account.service.security.ClientCredentialsProperties;

import feign.RequestInterceptor;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@EnableMethodSecurity
@EnableConfigurationProperties(ClientCredentialsProperties.class)
public class AccountApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccountApplication.class, args);
	}

	@Bean
	public RequestInterceptor oauth2FeignRequestInterceptor(ClientCredentialsProperties clientCredentials) {
		return new ClientCredentialsFeignInterceptor(clientCredentials);
	}
}
