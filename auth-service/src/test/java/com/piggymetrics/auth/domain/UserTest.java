package com.piggymetrics.auth.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class UserTest {

	@Test
	public void behavesAsAnEnabledUserDetailsWithoutAuthorities() {
		User u = new User();
		u.setUsername("test");
		u.setPassword("hash");

		assertEquals("test", u.getUsername());
		assertEquals("hash", u.getPassword());
		assertTrue(u.isAccountNonExpired());
		assertTrue(u.isAccountNonLocked());
		assertTrue(u.isCredentialsNonExpired());
		assertTrue(u.isEnabled());
		assertTrue(u.getAuthorities().isEmpty());
	}
}
