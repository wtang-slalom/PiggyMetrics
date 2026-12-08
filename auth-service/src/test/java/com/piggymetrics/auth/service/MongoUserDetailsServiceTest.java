package com.piggymetrics.auth.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.auth.domain.User;
import com.piggymetrics.auth.repository.UserRepository;
import com.piggymetrics.auth.service.security.MongoUserDetailsService;

public class MongoUserDetailsServiceTest {

	private MongoUserDetailsService service;
	private UserRepository repository;

	@BeforeEach
	public void setup() {
		repository = mock(UserRepository.class);
		service = new MongoUserDetailsService();
		ReflectionTestUtils.setField(service, "repository", repository);
	}

	@Test
	public void shouldLoadExistingUser() {
		User u = new User();
		u.setUsername("test");
		when(repository.findById("test")).thenReturn(java.util.Optional.of(u));

		UserDetails details = service.loadUserByUsername("test");

		assertSame(u, details);
		assertEquals("test", details.getUsername());
	}

	@Test
	public void shouldFailForUnknownUser() {
		assertThrows(UsernameNotFoundException.class, () -> {
		service.loadUserByUsername("nobody");
	});
	}
}
