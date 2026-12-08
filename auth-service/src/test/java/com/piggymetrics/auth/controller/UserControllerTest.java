package com.piggymetrics.auth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.piggymetrics.auth.domain.User;
import com.piggymetrics.auth.service.UserService;

/** Standalone MockMvc; {@code @PreAuthorize("#oauth2.hasScope('server')")} is covered by the end-to-end suite. */
public class UserControllerTest {

	private UserService service;
	private MockMvc mockMvc;

	@BeforeEach
	public void setup() {
		service = mock(UserService.class);
		UserController controller = new UserController();
		ReflectionTestUtils.setField(controller, "userService", service);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	public void shouldReturnCurrentPrincipal() throws Exception {
		// a real Principal: the controller returns it as JSON, which a Mockito mock cannot be serialized as
		Principal principal = new Principal() {
			@Override
			public String getName() {
				return "test";
			}
		};

		mockMvc.perform(get("/users/current").principal(principal))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("test"));
	}

	@Test
	public void shouldCreateUser() throws Exception {
		mockMvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test\",\"password\":\"secret1234\"}"))
				.andExpect(status().isOk());

		verify(service).create(Mockito.any(User.class));
	}

	@Test
	public void shouldRejectMalformedJson() throws Exception {
		mockMvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content("{oops"))
				.andExpect(status().isBadRequest());
	}
}
