package com.piggymetrics.notification.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.notification.client.AccountServiceClient;
import com.piggymetrics.notification.domain.NotificationType;
import com.piggymetrics.notification.domain.Recipient;

/** The service sends from {@code CompletableFuture.runAsync}, so verification waits with a timeout. */
public class NotificationServiceImplTest {

	private static final int WAIT_MS = 3000;

	private NotificationServiceImpl service;
	private AccountServiceClient client;
	private RecipientService recipientService;
	private EmailService emailService;

	@BeforeEach
	public void setup() {
		client = mock(AccountServiceClient.class);
		recipientService = mock(RecipientService.class);
		emailService = mock(EmailService.class);
		service = new NotificationServiceImpl();
		ReflectionTestUtils.setField(service, "client", client);
		ReflectionTestUtils.setField(service, "recipientService", recipientService);
		ReflectionTestUtils.setField(service, "emailService", emailService);
	}

	private Recipient recipient(String name) {
		Recipient r = new Recipient();
		r.setAccountName(name);
		r.setEmail(name + "@example.com");
		return r;
	}

	@Test
	public void shouldSendBackupWithAccountJsonAsAttachmentAndMarkNotified() throws Exception {
		Recipient r = recipient("test");
		when(recipientService.findReadyToNotify(NotificationType.BACKUP)).thenReturn(Collections.singletonList(r));
		when(client.getAccount("test")).thenReturn("{\"name\":\"test\"}");

		service.sendBackupNotifications();

		verify(emailService, timeout(WAIT_MS)).send(NotificationType.BACKUP, r, "{\"name\":\"test\"}");
		verify(recipientService, timeout(WAIT_MS)).markNotified(NotificationType.BACKUP, r);
	}

	@Test
	public void shouldSendRemindWithoutAttachmentAndNotCallAccountService() throws Exception {
		Recipient r = recipient("test");
		when(recipientService.findReadyToNotify(NotificationType.REMIND)).thenReturn(Collections.singletonList(r));

		service.sendRemindNotifications();

		verify(emailService, timeout(WAIT_MS)).send(NotificationType.REMIND, r, null);
		verify(recipientService, timeout(WAIT_MS)).markNotified(NotificationType.REMIND, r);
		verify(client, never()).getAccount("test");
	}

	@Test
	public void shouldDoNothingWhenNobodyIsReady() throws Exception {
		when(recipientService.findReadyToNotify(NotificationType.BACKUP)).thenReturn(Collections.<Recipient>emptyList());

		service.sendBackupNotifications();

		Thread.sleep(200);
		verifyNoMoreInteractions(emailService);
		verifyNoMoreInteractions(client);
	}

	@Test
	public void shouldNotMarkNotifiedWhenSendingFailsButStillHandleTheOthers() throws Exception {
		Recipient bad = recipient("bad");
		Recipient good = recipient("good");
		when(recipientService.findReadyToNotify(NotificationType.REMIND)).thenReturn(Arrays.asList(bad, good));
		doThrow(new RuntimeException("smtp down")).when(emailService).send(NotificationType.REMIND, bad, null);

		service.sendRemindNotifications();

		verify(recipientService, timeout(WAIT_MS)).markNotified(NotificationType.REMIND, good);
		verify(recipientService, never()).markNotified(NotificationType.REMIND, bad);
	}
}
