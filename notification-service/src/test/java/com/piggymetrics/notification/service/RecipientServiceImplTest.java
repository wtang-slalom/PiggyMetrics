package com.piggymetrics.notification.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.notification.domain.Frequency;
import com.piggymetrics.notification.domain.NotificationSettings;
import com.piggymetrics.notification.domain.NotificationType;
import com.piggymetrics.notification.domain.Recipient;
import com.piggymetrics.notification.repository.RecipientRepository;

public class RecipientServiceImplTest {

	private RecipientServiceImpl service;
	private RecipientRepository repository;

	@BeforeEach
	public void setup() {
		repository = mock(RecipientRepository.class);
		service = new RecipientServiceImpl();
		ReflectionTestUtils.setField(service, "repository", repository);
	}

	private NotificationSettings settings(Date lastNotified) {
		NotificationSettings s = new NotificationSettings();
		s.setActive(true);
		s.setFrequency(Frequency.WEEKLY);
		s.setLastNotified(lastNotified);
		return s;
	}

	private Recipient recipient(Date backupLast, Date remindLast) {
		Map<NotificationType, NotificationSettings> map = new EnumMap<>(NotificationType.class);
		map.put(NotificationType.BACKUP, settings(backupLast));
		map.put(NotificationType.REMIND, settings(remindLast));
		Recipient r = new Recipient();
		r.setEmail("test@example.com");
		r.setScheduledNotifications(map);
		return r;
	}

	@Test
	public void shouldFindByAccountName() {
		Recipient r = new Recipient();
		when(repository.findByAccountName("test")).thenReturn(r);
		assertSame(r, service.findByAccountName("test"));
	}

	@Test
	public void shouldFailWhenAccountNameIsEmpty() {
		assertThrows(IllegalArgumentException.class, () -> {
		service.findByAccountName("");
	});
	}

	@Test
	public void shouldSaveAndSetAccountNameAndMissingLastNotified() {
		Recipient r = recipient(null, null);

		Date before = new Date();
		Recipient saved = service.save("test", r);

		assertSame(r, saved);
		assertEquals("test", saved.getAccountName());
		for (NotificationSettings s : saved.getScheduledNotifications().values()) {
			assertNotNull(s.getLastNotified());
			assertTrue(!s.getLastNotified().before(before));
		}
		verify(repository, times(1)).save(r);
	}

	@Test
	public void shouldKeepExistingLastNotifiedOnSave() {
		Date old = new Date(1000L);
		Recipient r = recipient(old, null);

		service.save("test", r);

		assertEquals(old, r.getScheduledNotifications().get(NotificationType.BACKUP).getLastNotified());
		assertNotNull(r.getScheduledNotifications().get(NotificationType.REMIND).getLastNotified());
	}

	@Test
	public void shouldFindReadyForBackupAndRemindFromTheRightQuery() {
		List<Recipient> backup = Collections.singletonList(new Recipient());
		List<Recipient> remind = Collections.singletonList(new Recipient());
		when(repository.findReadyForBackup()).thenReturn(backup);
		when(repository.findReadyForRemind()).thenReturn(remind);

		assertSame(backup, service.findReadyToNotify(NotificationType.BACKUP));
		assertSame(remind, service.findReadyToNotify(NotificationType.REMIND));
	}

	@Test
	public void shouldMarkOnlyTheGivenTypeAsNotified() {
		Date old = new Date(1000L);
		Recipient r = recipient(old, old);

		service.markNotified(NotificationType.BACKUP, r);

		assertTrue(r.getScheduledNotifications().get(NotificationType.BACKUP).getLastNotified().after(old));
		assertEquals(old, r.getScheduledNotifications().get(NotificationType.REMIND).getLastNotified());
		verify(repository, times(1)).save(r);
	}
}
