package com.piggymetrics.auth.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.auth.domain.User;
import com.piggymetrics.auth.repository.UserRepository;
import com.piggymetrics.auth.service.security.MongoUserDetailsService;

public class MongoUserDetailsServiceTest {

	private MongoUserDetailsService service;
	private UserRepository repository;

	@Before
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

	@Test(expected = UsernameNotFoundException.class)
	public void shouldFailForUnknownUser() {
		service.loadUserByUsername("nobody");
	}
}
