package com.piggymetrics.statistics.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.piggymetrics.statistics.domain.Account;
import com.piggymetrics.statistics.domain.Currency;
import com.piggymetrics.statistics.domain.Item;
import com.piggymetrics.statistics.domain.Saving;
import com.piggymetrics.statistics.domain.TimePeriod;
import com.piggymetrics.statistics.domain.timeseries.DataPoint;
import com.piggymetrics.statistics.domain.timeseries.StatisticMetric;
import com.piggymetrics.statistics.repository.DataPointRepository;

/**
 * Characterization tests for the statistics calculation. Rates are stubbed so the numbers are deterministic.
 */
public class StatisticsServiceImplTest {

	private StatisticsServiceImpl service;
	private DataPointRepository repository;
	private ExchangeRatesService ratesService;

	@BeforeEach
	public void setup() {
		repository = mock(DataPointRepository.class);
		ratesService = mock(ExchangeRatesService.class);
		service = new StatisticsServiceImpl();
		ReflectionTestUtils.setField(service, "repository", repository);
		ReflectionTestUtils.setField(service, "ratesService", ratesService);

		Map<Currency, BigDecimal> rates = new HashMap<>();
		rates.put(Currency.USD, BigDecimal.ONE);
		rates.put(Currency.EUR, new BigDecimal("0.5"));
		rates.put(Currency.RUB, new BigDecimal("60"));
		when(ratesService.getCurrentRates()).thenReturn(rates);
		// identity conversion is enough unless a test overrides it
		when(ratesService.convert(eq(Currency.USD), eq(Currency.USD), org.mockito.Mockito.any(BigDecimal.class)))
				.thenAnswer(invocation -> invocation.getArguments()[2]);
	}

	private Item item(String title, String amount, Currency currency, TimePeriod period) {
		Item i = new Item();
		i.setTitle(title);
		i.setAmount(new BigDecimal(amount));
		i.setCurrency(currency);
		i.setPeriod(period);
		return i;
	}

	private Saving saving(String amount) {
		Saving s = new Saving();
		s.setAmount(new BigDecimal(amount));
		s.setCurrency(Currency.USD);
		s.setInterest(new BigDecimal("3.32"));
		s.setDeposit(true);
		s.setCapitalization(false);
		return s;
	}

	private DataPoint savedPoint() {
		ArgumentCaptor<DataPoint> captor = ArgumentCaptor.forClass(DataPoint.class);
		verify(repository, times(1)).save(captor.capture());
		return captor.getValue();
	}

	@Test
	public void shouldFindByAccountName() {
		List<DataPoint> points = Collections.singletonList(new DataPoint());
		when(repository.findByIdAccount("test")).thenReturn(points);

		assertSame(points, service.findByAccountName("test"));
	}

	@Test
	public void shouldFailToFindWhenNameIsEmpty() {
		assertThrows(IllegalArgumentException.class, () -> {
		service.findByAccountName("");
	});
	}

	@Test
	public void shouldSaveDataPointForTodayWithNormalizedDailyAmounts() {
		Account account = new Account();
		account.setIncomes(Arrays.asList(item("Salary", "3000", Currency.USD, TimePeriod.MONTH)));
		account.setExpenses(Arrays.asList(item("Grocery", "10", Currency.USD, TimePeriod.DAY)));
		account.setSaving(saving("1500"));

		service.save("test", account);

		DataPoint point = savedPoint();
		assertEquals("test", point.getId().getAccount());
		Date today = Date.from(LocalDate.now().atStartOfDay().atZone(ZoneId.systemDefault()).toInstant());
		assertEquals(today, point.getId().getDate());

		// Salary: 3000 USD / MONTH(30.4368) at scale 4 HALF_UP
		BigDecimal expectedSalary = new BigDecimal("3000")
				.divide(TimePeriod.MONTH.getBaseRatio(), 4, RoundingMode.HALF_UP);
		assertEquals(1, point.getIncomes().size());
		assertEquals("Salary", point.getIncomes().iterator().next().getTitle());
		assertEquals(0, expectedSalary.compareTo(point.getIncomes().iterator().next().getAmount()));

		assertEquals(0, new BigDecimal("10").compareTo(point.getExpenses().iterator().next().getAmount()));

		Map<StatisticMetric, BigDecimal> stats = point.getStatistics();
		assertEquals(3, stats.size());
		assertEquals(0, expectedSalary.compareTo(stats.get(StatisticMetric.INCOMES_AMOUNT)));
		assertEquals(0, new BigDecimal("10").compareTo(stats.get(StatisticMetric.EXPENSES_AMOUNT)));
		assertEquals(0, new BigDecimal("1500").compareTo(stats.get(StatisticMetric.SAVING_AMOUNT)));
		assertNotNull(point.getRates());
	}

	@Test
	public void shouldSumSeveralItemsAndZeroWhenNone() {
		Account account = new Account();
		account.setIncomes(Arrays.asList(
				item("A", "10", Currency.USD, TimePeriod.DAY),
				item("B", "5", Currency.USD, TimePeriod.DAY)));
		account.setExpenses(Collections.<Item>emptyList());
		account.setSaving(saving("0"));

		service.save("test", account);

		Map<StatisticMetric, BigDecimal> stats = savedPoint().getStatistics();
		assertEquals(0, new BigDecimal("15").compareTo(stats.get(StatisticMetric.INCOMES_AMOUNT)));
		assertEquals(0, BigDecimal.ZERO.compareTo(stats.get(StatisticMetric.EXPENSES_AMOUNT)));
		assertEquals(0, BigDecimal.ZERO.compareTo(stats.get(StatisticMetric.SAVING_AMOUNT)));
	}

	@Test
	public void shouldNormalizeEveryTimePeriodToDays() {
		for (TimePeriod p : TimePeriod.values()) {
			Account account = new Account();
			account.setIncomes(Arrays.asList(item("X", "100", Currency.USD, p)));
			account.setExpenses(Collections.<Item>emptyList());
			account.setSaving(saving("0"));

			DataPointRepository fresh = mock(DataPointRepository.class);
			ReflectionTestUtils.setField(service, "repository", fresh);
			service.save("test", account);

			ArgumentCaptor<DataPoint> captor = ArgumentCaptor.forClass(DataPoint.class);
			verify(fresh).save(captor.capture());
			BigDecimal expected = new BigDecimal("100").divide(p.getBaseRatio(), 4, RoundingMode.HALF_UP);
			assertEquals(0, expected.compareTo(captor.getValue().getIncomes().iterator().next().getAmount()), "period " + p);
		}
	}

	/**
	 * Known quirk (pre-existing): ItemMetric.equals ignores case but hashCode does not, so the HashSet keeps both.
	 * If this changes after the migration, it is a behaviour change, not a fix to accept silently.
	 */
	@Test
	public void shouldKeepTitlesDifferingOnlyByCaseBecauseHashCodeIsCaseSensitive() {
		Account account = new Account();
		account.setIncomes(Arrays.asList(
				item("Salary", "10", Currency.USD, TimePeriod.DAY),
				item("SALARY", "20", Currency.USD, TimePeriod.DAY)));
		account.setExpenses(Collections.<Item>emptyList());
		account.setSaving(saving("0"));

		service.save("test", account);

		assertEquals(2, savedPoint().getIncomes().size());
	}
}
