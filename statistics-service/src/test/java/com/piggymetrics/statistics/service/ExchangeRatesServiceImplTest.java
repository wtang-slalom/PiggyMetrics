package com.piggymetrics.statistics.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.statistics.client.ExchangeRatesClient;
import com.piggymetrics.statistics.domain.Currency;
import com.piggymetrics.statistics.domain.ExchangeRatesContainer;

/**
 * Characterization tests: pin the current behaviour so it can be compared after the migration.
 * Plain JUnit 4 + Mockito, no Spring context.
 */
public class ExchangeRatesServiceImplTest {

	private ExchangeRatesServiceImpl service;
	private ExchangeRatesClient client;

	@BeforeEach
	public void setup() {
		client = mock(ExchangeRatesClient.class);
		service = new ExchangeRatesServiceImpl();
		ReflectionTestUtils.setField(service, "client", client);
	}

	private ExchangeRatesContainer container(LocalDate date, String eur, String rub) {
		Map<String, BigDecimal> rates = new HashMap<>();
		rates.put("EUR", new BigDecimal(eur));
		rates.put("RUB", new BigDecimal(rub));
		ExchangeRatesContainer c = new ExchangeRatesContainer();
		c.setBase(Currency.USD);
		c.setDate(date);
		c.setRates(rates);
		return c;
	}

	@Test
	public void shouldUseRatesFromClientAndAlwaysReturnOneForUsd() {
		when(client.getRates(Currency.USD)).thenReturn(container(LocalDate.now(), "0.5", "60"));

		Map<Currency, BigDecimal> rates = service.getCurrentRates();

		assertEquals(3, rates.size());
		assertEquals(0, new BigDecimal("0.5").compareTo(rates.get(Currency.EUR)));
		assertEquals(0, new BigDecimal("60").compareTo(rates.get(Currency.RUB)));
		assertEquals(0, BigDecimal.ONE.compareTo(rates.get(Currency.USD)));
	}

	@Test
	public void shouldFallBackToBuiltInUsdRatesWhenClientReturnsNull() {
		when(client.getRates(Currency.USD)).thenReturn(null);

		Map<Currency, BigDecimal> rates = service.getCurrentRates();

		assertEquals(0, new BigDecimal("0.81255").compareTo(rates.get(Currency.EUR)));
		assertEquals(0, new BigDecimal("57.12").compareTo(rates.get(Currency.RUB)));
		assertEquals(0, BigDecimal.ONE.compareTo(rates.get(Currency.USD)));
	}

	@Test
	public void shouldCacheRatesForTheSameDay() {
		when(client.getRates(Currency.USD)).thenReturn(container(LocalDate.now(), "0.5", "60"));

		service.getCurrentRates();
		service.getCurrentRates();
		service.getCurrentRates();

		verify(client, times(1)).getRates(Currency.USD);
	}

	@Test
	public void shouldReloadRatesWhenCachedOnesAreFromAnotherDay() {
		when(client.getRates(Currency.USD))
				.thenReturn(container(LocalDate.now().minusDays(1), "0.5", "60"))
				.thenReturn(container(LocalDate.now(), "0.6", "61"));

		Map<Currency, BigDecimal> first = service.getCurrentRates();
		Map<Currency, BigDecimal> second = service.getCurrentRates();

		verify(client, times(2)).getRates(Currency.USD);
		assertEquals(0, new BigDecimal("0.5").compareTo(first.get(Currency.EUR)));
		assertEquals(0, new BigDecimal("0.6").compareTo(second.get(Currency.EUR)));
	}

	@Test
	public void shouldConvertSameCurrencyToSameAmount() {
		when(client.getRates(Currency.USD)).thenReturn(container(LocalDate.now(), "0.5", "60"));

		BigDecimal result = service.convert(Currency.USD, Currency.USD, new BigDecimal("100"));

		assertEquals(0, new BigDecimal("100").compareTo(result));
	}

	@Test
	public void shouldConvertUsdToEurAndRub() {
		when(client.getRates(Currency.USD)).thenReturn(container(LocalDate.now(), "0.5", "60"));

		assertEquals(0, new BigDecimal("50").compareTo(service.convert(Currency.USD, Currency.EUR, new BigDecimal("100"))));
		assertEquals(0, new BigDecimal("6000").compareTo(service.convert(Currency.USD, Currency.RUB, new BigDecimal("100"))));
	}

	@Test
	public void shouldConvertToUsdUsingRatioRoundedToFourDecimals() {
		when(client.getRates(Currency.USD)).thenReturn(container(LocalDate.now(), "0.5", "60"));

		// ratio = 1 / 60 = 0.0167 (4 decimals, HALF_UP), so 600 RUB -> 10.0200 USD
		BigDecimal result = service.convert(Currency.RUB, Currency.USD, new BigDecimal("600"));

		assertEquals(0, new BigDecimal("10.0200").compareTo(result));
	}

	@Test
	public void shouldRejectNullAmount() {
		assertThrows(IllegalArgumentException.class, () -> {
		service.convert(Currency.USD, Currency.EUR, null);
	});
	}

	@Test
	public void shouldProvideDefaultRatesWithoutAnyRemoteCall() {
		when(client.getRates(Currency.USD)).thenReturn(null);
		assertNotNull(service.getCurrentRates());
		assertTrue(service.getCurrentRates().containsKey(Currency.EUR));
	}
}
