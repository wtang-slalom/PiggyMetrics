package com.piggymetrics.gateway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The gateway has little Java code; routing and the Zuul filter chain are covered by the end-to-end suite. */
public class GatewayUnitTest {

	@Test
	public void customEndpointAnswersCustom() throws Exception {
		MockMvcBuilders.standaloneSetup(new CustomController()).build()
				.perform(get("/custom"))
				.andExpect(status().isOk())
				.andExpect(content().string("custom"));
	}

	@Test
	public void preFilterIsAnOrderedPreFilterThatAlwaysApplies() {
		PreFilter filter = new PreFilter();
		assertEquals("pre", filter.filterType());
		assertEquals(1, filter.filterOrder());
		assertTrue(filter.shouldFilter());
	}
}
