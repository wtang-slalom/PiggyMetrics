package com.piggymetrics.statistics.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.piggymetrics.statistics.domain.Account;
import com.piggymetrics.statistics.domain.timeseries.DataPoint;
import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import com.piggymetrics.statistics.service.StatisticsService;

/**
 * Standalone MockMvc: HTTP mapping, JSON, validation. Method security ({@code @PreAuthorize}) is NOT active here;
 * it is covered by the end-to-end suite.
 */
public class StatisticsControllerTest {

	private static final String VALID_BODY = "{\"incomes\":[],\"expenses\":[],"
			+ "\"saving\":{\"amount\":100,\"currency\":\"USD\",\"interest\":1,\"deposit\":true,\"capitalization\":true}}";

	private StatisticsService service;
	private MockMvc mockMvc;

	@BeforeEach
	public void setup() {
		service = mock(StatisticsService.class);
		StatisticsController controller = new StatisticsController();
		ReflectionTestUtils.setField(controller, "statisticsService", service);
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	private DataPoint point(String account) {
		DataPoint p = new DataPoint();
		p.setId(new DataPointId(account, new java.util.Date(0)));
		return p;
	}

	@Test
	public void shouldReturnCurrentAccountStatisticsForPrincipal() throws Exception {
		Principal principal = Mockito.mock(Principal.class);
		when(principal.getName()).thenReturn("test");
		when(service.findByAccountName("test")).thenReturn(Arrays.asList(point("test")));

		mockMvc.perform(get("/current").principal(principal))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id.account").value("test"));
	}

	@Test
	public void shouldReturnStatisticsByName() throws Exception {
		when(service.findByAccountName("demo")).thenReturn(Collections.<DataPoint>emptyList());

		mockMvc.perform(get("/demo"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray());
	}

	@Test
	public void shouldSaveStatistics() throws Exception {
		mockMvc.perform(put("/test").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isOk());

		verify(service).save(Mockito.eq("test"), Mockito.any(Account.class));
	}

	@Test
	public void shouldRejectSavingWhenSavingIsMissing() throws Exception {
		mockMvc.perform(put("/test").contentType(MediaType.APPLICATION_JSON)
				.content("{\"incomes\":[],\"expenses\":[]}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldRejectMalformedJson() throws Exception {
		mockMvc.perform(put("/test").contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest());
	}

	@Test
	public void shouldFailOnTheFakeExceptionUser() throws Exception {
		try {
			mockMvc.perform(put("/exception").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY));
			org.junit.jupiter.api.Assertions.fail("expected the fake statistics exception");
		} catch (Exception e) {
			org.junit.jupiter.api.Assertions.assertTrue(String.valueOf(e.getCause()).contains("fake statistics exception"));
		}
	}
}
