package com.piggymetrics.account.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.piggymetrics.account.domain.Account;
import com.piggymetrics.account.domain.User;
import com.piggymetrics.account.service.AccountService;

/** Error paths of the REST API (validation and the IllegalArgumentException to 400 mapping). */
public class AccountControllerValidationTest {

	private static final String VALID_ACCOUNT = "{\"incomes\":[],\"expenses\":[],\"note\":\"n\","
			+ "\"saving\":{\"amount\":1,\"currency\":\"USD\",\"interest\":1,\"deposit\":false,\"capitalization\":false}}";

	private AccountService service;
	private MockMvc mockMvc;
	private Principal principal;

	@BeforeEach
	public void setup() {
		service = mock(AccountService.class);
		AccountController controller = new AccountController();
		ReflectionTestUtils.setField(controller, "accountService", service);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ErrorHandler()).build();
		principal = mock(Principal.class);
		when(principal.getName()).thenReturn("test");
	}

	@Test
	public void shouldRejectNewUserWithShortPassword() throws Exception {
		mockMvc.perform(post("/").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test\",\"password\":\"123\"}"))
				.andExpect(status().isBadRequest());
		verify(service, never()).create(Mockito.any(User.class));
	}

	@Test
	public void shouldRejectNewUserWithoutBody() throws Exception {
		mockMvc.perform(post("/").contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldMapDuplicateAccountToBadRequest() throws Exception {
		when(service.create(Mockito.any(User.class))).thenThrow(new IllegalArgumentException("account already exists: test"));

		mockMvc.perform(post("/").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test\",\"password\":\"secret1234\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldCreateAccountAndReturnIt() throws Exception {
		Account created = new Account();
		created.setName("test");
		when(service.create(Mockito.any(User.class))).thenReturn(created);

		mockMvc.perform(post("/").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test\",\"password\":\"secret1234\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("test"));
	}

	@Test
	public void shouldRejectCurrentAccountUpdateWithoutSaving() throws Exception {
		mockMvc.perform(put("/current").principal(principal).contentType(MediaType.APPLICATION_JSON)
				.content("{\"incomes\":[],\"expenses\":[]}"))
				.andExpect(status().isBadRequest());
		verify(service, never()).saveChanges(Mockito.eq("test"), Mockito.any(Account.class));
	}

	@Test
	public void shouldRejectCurrentAccountUpdateWithInvalidItem() throws Exception {
		String body = VALID_ACCOUNT.replace("\"incomes\":[]",
				"\"incomes\":[{\"title\":\"\",\"amount\":1,\"currency\":\"USD\",\"period\":\"DAY\",\"icon\":\"x\"}]");
		mockMvc.perform(put("/current").principal(principal).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldRejectUnknownCurrency() throws Exception {
		mockMvc.perform(put("/current").principal(principal).contentType(MediaType.APPLICATION_JSON)
				.content(VALID_ACCOUNT.replace("\"USD\"", "\"GBP\"")))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldAcceptValidCurrentAccountUpdate() throws Exception {
		mockMvc.perform(put("/current").principal(principal).contentType(MediaType.APPLICATION_JSON)
				.content(VALID_ACCOUNT))
				.andExpect(status().isOk());
		verify(service).saveChanges(Mockito.eq("test"), Mockito.any(Account.class));
	}

	@Test
	public void shouldMapUpdateOfMissingAccountToBadRequest() throws Exception {
		Mockito.doThrow(new IllegalArgumentException("can't find account")).when(service)
				.saveChanges(Mockito.eq("test"), Mockito.any(Account.class));

		mockMvc.perform(put("/current").principal(principal).contentType(MediaType.APPLICATION_JSON)
				.content(VALID_ACCOUNT))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void unknownAccountIsAnEmptyOkResponse() throws Exception {
		mockMvc.perform(get("/nobody")).andExpect(status().isOk());
	}
}
