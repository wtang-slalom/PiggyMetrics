package com.piggymetrics.notification.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.piggymetrics.notification.domain.Recipient;
import com.piggymetrics.notification.service.RecipientService;

public class RecipientControllerTest {

	private static final String VALID = "{\"email\":\"test@example.com\",\"scheduledNotifications\":{"
			+ "\"BACKUP\":{\"active\":true,\"frequency\":\"WEEKLY\"},"
			+ "\"REMIND\":{\"active\":false,\"frequency\":\"MONTHLY\"}}}";

	private RecipientService service;
	private MockMvc mockMvc;
	private Principal principal;

	@BeforeEach
	public void setup() {
		service = mock(RecipientService.class);
		RecipientController controller = new RecipientController();
		ReflectionTestUtils.setField(controller, "recipientService", service);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
		principal = mock(Principal.class);
		when(principal.getName()).thenReturn("test");
	}

	@Test
	public void shouldGetCurrentRecipient() throws Exception {
		Recipient r = new Recipient();
		r.setAccountName("test");
		r.setEmail("test@example.com");
		when(service.findByAccountName("test")).thenReturn(r);

		mockMvc.perform(get("/recipients/current").principal(principal))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accountName").value("test"))
				.andExpect(jsonPath("$.email").value("test@example.com"));
	}

	@Test
	public void shouldSaveCurrentRecipientSettingsAndEchoThem() throws Exception {
		when(service.save(Mockito.eq("test"), Mockito.any(Recipient.class))).thenAnswer(i -> i.getArguments()[1]);

		mockMvc.perform(put("/recipients/current").principal(principal)
				.contentType(MediaType.APPLICATION_JSON).content(VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("test@example.com"))
				.andExpect(jsonPath("$.scheduledNotifications.BACKUP.frequency").value("WEEKLY"));

		verify(service).save(Mockito.eq("test"), Mockito.any(Recipient.class));
	}

	@Test
	public void shouldRejectInvalidEmail() throws Exception {
		mockMvc.perform(put("/recipients/current").principal(principal)
				.contentType(MediaType.APPLICATION_JSON)
				.content(VALID.replace("test@example.com", "not-an-email")))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldRejectMissingEmail() throws Exception {
		mockMvc.perform(put("/recipients/current").principal(principal)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"scheduledNotifications\":{}}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldRejectSettingsWithMissingActiveFlag() throws Exception {
		mockMvc.perform(put("/recipients/current").principal(principal)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"test@example.com\",\"scheduledNotifications\":{\"BACKUP\":{\"frequency\":\"WEEKLY\"}}}"))
				.andExpect(status().isBadRequest());
	}
}
