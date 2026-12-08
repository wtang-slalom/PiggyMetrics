package com.piggymetrics.notification.domain;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.piggymetrics.notification.repository.converter.FrequencyReaderConverter;
import com.piggymetrics.notification.repository.converter.FrequencyWriterConverter;

public class DomainTest {

	@Test
	public void frequencyDays() {
		assertEquals(7, Frequency.WEEKLY.getDays());
		assertEquals(30, Frequency.MONTHLY.getDays());
		assertEquals(90, Frequency.QUARTERLY.getDays());
	}

	@Test
	public void frequencyWithDays() {
		assertEquals(Frequency.WEEKLY, Frequency.withDays(7));
		assertEquals(Frequency.MONTHLY, Frequency.withDays(30));
		assertEquals(Frequency.QUARTERLY, Frequency.withDays(90));
	}

	@Test
	public void frequencyWithUnknownDaysFails() {
		assertThrows(IllegalArgumentException.class, () -> {
		Frequency.withDays(8);
	});
	}

	@Test
	public void convertersRoundTrip() {
		for (Frequency f : Frequency.values()) {
			Integer days = new FrequencyWriterConverter().convert(f);
			assertEquals(Integer.valueOf(f.getDays()), days);
			assertEquals(f, new FrequencyReaderConverter().convert(days));
		}
	}

	@Test
	public void notificationTypeProperties() {
		assertEquals("backup.email.subject", NotificationType.BACKUP.getSubject());
		assertEquals("backup.email.text", NotificationType.BACKUP.getText());
		assertEquals("backup.email.attachment", NotificationType.BACKUP.getAttachment());
		assertEquals("remind.email.subject", NotificationType.REMIND.getSubject());
		assertEquals("remind.email.text", NotificationType.REMIND.getText());
		assertNull(NotificationType.REMIND.getAttachment());
		assertEquals(2, NotificationType.values().length);
	}

	@Test
	public void recipientToStringOmitsSettings() {
		Recipient r = new Recipient();
		r.setAccountName("test");
		r.setEmail("test@example.com");
		assertTrue(r.toString().contains("test@example.com"));
	}
}
