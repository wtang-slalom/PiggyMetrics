package com.piggymetrics.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.notification.domain.NotificationType;
import com.piggymetrics.notification.domain.Recipient;

/** Builds the real MIME message with a mocked mail sender (no SMTP). {@code jakarta.mail} becomes {@code jakarta.mail} at hop 2. */
public class EmailServiceImplTest {

	private EmailServiceImpl service;
	private JavaMailSender mailSender;

	@BeforeEach
	public void setup() {
		mailSender = mock(JavaMailSender.class);
		when(mailSender.createMimeMessage()).thenReturn(new JavaMailSenderImpl().createMimeMessage());

		MockEnvironment env = new MockEnvironment()
				.withProperty("backup.email.subject", "Backup subject")
				.withProperty("backup.email.text", "Hello {0}, backup attached")
				.withProperty("backup.email.attachment", "backup.json")
				.withProperty("remind.email.subject", "Remind subject")
				.withProperty("remind.email.text", "Hello {0}, please update");

		service = new EmailServiceImpl();
		ReflectionTestUtils.setField(service, "mailSender", mailSender);
		ReflectionTestUtils.setField(service, "env", env);
	}

	private Recipient recipient() {
		Recipient r = new Recipient();
		r.setAccountName("test");
		r.setEmail("test@example.com");
		return r;
	}

	private MimeMessage sentMessage() {
		ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
		verify(mailSender).send(captor.capture());
		return captor.getValue();
	}

	@Test
	public void shouldSendRemindWithSubjectTextAndNoAttachment() throws Exception {
		service.send(NotificationType.REMIND, recipient(), null);

		MimeMessage m = sentMessage();
		assertEquals("Remind subject", m.getSubject());
		assertEquals("test@example.com", m.getAllRecipients()[0].toString());
		m.saveChanges();
		Multipart mp = (Multipart) m.getContent();
		assertTrue(mp.getCount() >= 1);
		assertTrue(contentContains(mp, "Hello test, please update"));
		assertTrue(!contentContains(mp, "backup.json"));
	}

	@Test
	public void shouldSendBackupWithAttachment() throws Exception {
		service.send(NotificationType.BACKUP, recipient(), "{\"name\":\"test\"}");

		MimeMessage m = sentMessage();
		assertEquals("Backup subject", m.getSubject());
		m.saveChanges();
		Multipart mp = (Multipart) m.getContent();
		assertTrue(contentContains(mp, "Hello test, backup attached"));
		assertTrue(contentContains(mp, "backup.json"));
	}

	@Test
	public void shouldIgnoreEmptyAttachment() throws Exception {
		service.send(NotificationType.BACKUP, recipient(), "");

		MimeMessage m = sentMessage();
		m.saveChanges();
		assertTrue(!contentContains((Multipart) m.getContent(), "backup.json"));
	}

	private boolean contentContains(Multipart mp, String text) throws Exception {
		for (int i = 0; i < mp.getCount(); i++) {
			jakarta.mail.BodyPart part = mp.getBodyPart(i);
			Object c = part.getContent();
			if (c instanceof Multipart) {
				if (contentContains((Multipart) c, text)) return true;
			} else if (c instanceof String && ((String) c).contains(text)) {
				return true;
			}
			if (part.getFileName() != null && part.getFileName().contains(text)) return true;
		}
		return false;
	}
}
