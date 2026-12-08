package com.piggymetrics.account.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.account.client.AuthServiceClient;
import com.piggymetrics.account.client.StatisticsServiceClient;
import com.piggymetrics.account.domain.Account;
import com.piggymetrics.account.domain.Saving;
import com.piggymetrics.account.domain.User;
import com.piggymetrics.account.repository.AccountRepository;

/** Ordering and failure handling in AccountServiceImpl (complements AccountServiceTest). */
public class AccountServiceFailureTest {

	private AccountServiceImpl service;
	private AccountRepository repository;
	private AuthServiceClient authClient;
	private StatisticsServiceClient statisticsClient;

	@BeforeEach
	public void setup() {
		repository = mock(AccountRepository.class);
		authClient = mock(AuthServiceClient.class);
		statisticsClient = mock(StatisticsServiceClient.class);
		service = new AccountServiceImpl();
		ReflectionTestUtils.setField(service, "repository", repository);
		ReflectionTestUtils.setField(service, "authClient", authClient);
		ReflectionTestUtils.setField(service, "statisticsClient", statisticsClient);
	}

	private User user() {
		User u = new User();
		u.setUsername("test");
		u.setPassword("secret1234");
		return u;
	}

	@Test
	public void shouldRefuseToCreateExistingAccountWithoutCallingAuthOrSaving() {
		when(repository.findByName("test")).thenReturn(new Account());

		try {
			service.create(user());
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException e) {
			assertEquals("account already exists: test", e.getMessage());
		}
		verify(authClient, never()).createUser(Mockito.any(User.class));
		verify(repository, never()).save(Mockito.any(Account.class));
	}

	@Test
	public void shouldNotSaveAccountWhenAuthUserCreationFails() {
		doThrow(new IllegalStateException("auth down")).when(authClient).createUser(Mockito.any(User.class));

		try {
			service.create(user());
			fail("expected IllegalStateException");
		} catch (IllegalStateException expected) {
			// ok
		}
		verify(repository, never()).save(Mockito.any(Account.class));
	}

	@Test
	public void shouldNotCallStatisticsWhenAccountIsUnknown() {
		Account update = new Account();
		update.setSaving(new Saving());
		update.setIncomes(Collections.<com.piggymetrics.account.domain.Item>emptyList());
		update.setExpenses(Collections.<com.piggymetrics.account.domain.Item>emptyList());

		try {
			service.saveChanges("nobody", update);
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException e) {
			assertEquals("can't find account with name nobody", e.getMessage());
		}
		verify(statisticsClient, never()).updateStatistics(Mockito.eq("nobody"), Mockito.any(Account.class));
		verify(repository, never()).save(Mockito.any(Account.class));
	}

	@Test
	public void shouldSaveBeforeUpdatingStatistics() {
		Account existing = new Account();
		when(repository.findByName("test")).thenReturn(existing);
		Account update = new Account();
		update.setSaving(new Saving());

		service.saveChanges("test", update);

		org.mockito.InOrder order = Mockito.inOrder(repository, statisticsClient);
		order.verify(repository).save(existing);
		order.verify(statisticsClient).updateStatistics("test", existing);
	}
}
