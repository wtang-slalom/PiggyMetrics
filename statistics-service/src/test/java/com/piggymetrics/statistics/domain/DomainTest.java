package com.piggymetrics.statistics.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import com.piggymetrics.statistics.domain.timeseries.ItemMetric;

public class DomainTest {

	@Test
	public void baseCurrencyIsUsdAndBasePeriodIsDay() {
		assertEquals(Currency.USD, Currency.getBase());
		assertEquals(TimePeriod.DAY, TimePeriod.getBase());
	}

	@Test
	public void currenciesAreUsdEurRub() {
		assertEquals(3, Currency.values().length);
		assertEquals(Currency.valueOf("RUB"), Currency.RUB);
	}

	@Test
	public void timePeriodBaseRatiosAreInDays() {
		assertEquals(0, BigDecimal.ONE.compareTo(TimePeriod.DAY.getBaseRatio()));
		assertEquals(365.2425, TimePeriod.YEAR.getBaseRatio().doubleValue(), 0.0000001);
		assertEquals(91.3106, TimePeriod.QUARTER.getBaseRatio().doubleValue(), 0.0000001);
		assertEquals(30.4368, TimePeriod.MONTH.getBaseRatio().doubleValue(), 0.0000001);
		assertEquals(0.0416, TimePeriod.HOUR.getBaseRatio().doubleValue(), 0.0000001);
	}

	@Test
	public void itemMetricEqualityIgnoresCaseAndAmount() {
		ItemMetric a = new ItemMetric("Rent", BigDecimal.ONE);
		ItemMetric b = new ItemMetric("rent", BigDecimal.TEN);
		assertTrue(a.equals(b));
		assertFalse(a.equals(new ItemMetric("Food", BigDecimal.ONE)));
		Set<ItemMetric> set = new HashSet<>();
		set.add(a);
		set.add(new ItemMetric("Rent", BigDecimal.ZERO));
		assertEquals(1, set.size());
	}

	@Test
	public void dataPointIdExposesAccountAndDate() {
		Date now = new Date();
		DataPointId id = new DataPointId("test", now);
		assertEquals("test", id.getAccount());
		assertEquals(now, id.getDate());
		assertTrue(id.toString().contains("test"));
	}
}
