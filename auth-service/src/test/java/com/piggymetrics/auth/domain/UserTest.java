package com.piggymetrics.auth.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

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
		assertNull(u.getAuthorities());
	}
}
