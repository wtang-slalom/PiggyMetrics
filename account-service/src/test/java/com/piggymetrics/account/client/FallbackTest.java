package com.piggymetrics.account.client;

import org.junit.jupiter.api.Test;

import com.piggymetrics.account.domain.Account;
import com.piggymetrics.account.domain.User;

/** The Feign fallbacks swallow the call (log only). The circuit breaker that triggers them is covered by the end-to-end suite. */
public class FallbackTest {

	@Test
	public void authFallbackDoesNothing() {
		new AuthServiceClientFallback().createUser(new User());
	}

	@Test
	public void statisticsFallbackDoesNothing() {
		new StatisticsServiceClientFallback().updateStatistics("test", new Account());
	}
}
