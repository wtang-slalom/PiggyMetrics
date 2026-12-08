package com.piggymetrics.auth.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.auth.domain.User;
import com.piggymetrics.auth.repository.UserRepository;

/**
 * Uses {@code repository.findOne(...)} (Spring Data 1.x). Spring Data 2 renames it to {@code findById},
 * so the stubbing line is expected to change at hop 1.
 */
public class UserServiceImplTest {

	private UserServiceImpl service;
	private UserRepository repository;

	@Before
	public void setup() {
		repository = mock(UserRepository.class);
		service = new UserServiceImpl();
		ReflectionTestUtils.setField(service, "repository", repository);
	}

	private User user(String name, String password) {
		User u = new User();
		u.setUsername(name);
		u.setPassword(password);
		return u;
	}

	@Test
	public void shouldStoreBcryptHashNotThePlainPassword() {
		User u = user("test", "secret1234");

		service.create(u);

		ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
		verify(repository, times(1)).save(captor.capture());
		String stored = captor.getValue().getPassword();
		assertNotEquals("secret1234", stored);
		assertTrue(stored.startsWith("$2"));
		assertTrue(new BCryptPasswordEncoder().matches("secret1234", stored));
		assertEquals("test", captor.getValue().getUsername());
	}

	@Test(expected = IllegalArgumentException.class)
	public void shouldRejectExistingUser() {
		when(repository.findOne("test")).thenReturn(user("test", "x"));

		try {
			service.create(user("test", "secret1234"));
		} finally {
			verify(repository, never()).save(org.mockito.Mockito.any(User.class));
		}
	}
}
