package com.piggymetrics.account.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;

/** Bean-validation rules of the REST payloads. {@code jakarta.validation} becomes {@code jakarta.validation} at hop 2. */
public class ValidationTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	private User user(String name, String password) {
		User u = new User();
		u.setUsername(name);
		u.setPassword(password);
		return u;
	}

	private Item item() {
		Item i = new Item();
		i.setTitle("Rent");
		i.setAmount(new BigDecimal(10));
		i.setCurrency(Currency.USD);
		i.setPeriod(TimePeriod.MONTH);
		i.setIcon("home");
		return i;
	}

	private Saving saving() {
		Saving s = new Saving();
		s.setAmount(BigDecimal.ONE);
		s.setCurrency(Currency.USD);
		s.setInterest(BigDecimal.ONE);
		s.setDeposit(false);
		s.setCapitalization(false);
		return s;
	}

	private Account account() {
		Account a = new Account();
		a.setIncomes(Collections.singletonList(item()));
		a.setExpenses(Collections.singletonList(item()));
		a.setSaving(saving());
		a.setNote("note");
		return a;
	}

	@Test
	public void validUserHasNoViolations() {
		assertTrue(validator.validate(user("abc", "123456")).isEmpty());
		assertTrue(validator.validate(user("a-name-of-20-chars-x", "p")).size() == 1); // only the password is wrong
	}

	@Test
	public void usernameMustBe3To20Chars() {
		assertEquals(1, validator.validate(user("ab", "123456")).size());
		assertEquals(1, validator.validate(user("a123456789012345678901", "123456")).size());
		assertEquals(1, validator.validate(user(null, "123456")).size());
	}

	@Test
	public void passwordMustBe6To40Chars() {
		assertEquals(1, validator.validate(user("abc", "12345")).size());
		StringBuilder longPw = new StringBuilder();
		for (int i = 0; i < 41; i++) longPw.append('x');
		assertEquals(1, validator.validate(user("abc", longPw.toString())).size());
		assertEquals(1, validator.validate(user("abc", null)).size());
	}

	@Test
	public void validAccountHasNoViolations() {
		assertTrue(validator.validate(account()).isEmpty());
	}

	@Test
	public void savingIsRequired() {
		Account a = account();
		a.setSaving(null);
		Set<ConstraintViolation<Account>> v = validator.validate(a);
		assertEquals(1, v.size());
		assertEquals("saving", v.iterator().next().getPropertyPath().toString());
	}

	@Test
	public void itemTitleMustBe1To20CharsAndIsValidatedThroughTheAccount() {
		Item bad = item();
		bad.setTitle("");
		Account a = account();
		a.setIncomes(Arrays.asList(bad));
		assertEquals(1, validator.validate(a).size());

		bad.setTitle("123456789012345678901");
		assertEquals(1, validator.validate(a).size());
	}

	@Test
	public void itemFieldsAreAllRequired() {
		Item empty = new Item();
		assertEquals(5, validator.validate(empty).size());
	}

	@Test
	public void savingFieldsAreAllRequired() {
		assertEquals(5, validator.validate(new Saving()).size());
	}

	@Test
	public void noteIsLimitedTo20000Chars() {
		Account a = account();
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 20001; i++) sb.append('n');
		a.setNote(sb.toString());
		assertEquals(1, validator.validate(a).size());
		a.setNote(sb.substring(1));
		assertTrue(validator.validate(a).isEmpty());
	}

	@Test
	public void defaultCurrencyIsUsd() {
		assertEquals(Currency.USD, Currency.getDefault());
		assertEquals(5, TimePeriod.values().length);
	}
}
