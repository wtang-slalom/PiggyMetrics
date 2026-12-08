package com.piggymetrics.statistics.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Date;

import org.junit.jupiter.api.Test;

import org.bson.Document;
import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import com.piggymetrics.statistics.repository.converter.DataPointIdReaderConverter;
import com.piggymetrics.statistics.repository.converter.DataPointIdWriterConverter;

/** Hop 1: the converters moved from the legacy {@code DBObject} to {@code org.bson.Document}; same assertions. */
public class DataPointIdConverterTest {

	@Test
	public void shouldWriteAndReadBack() {
		Date date = new Date();
		DataPointId id = new DataPointId("test", date);

		Document written = new DataPointIdWriterConverter().convert(id);
		assertEquals("test", written.get("account"));
		assertEquals(date, written.get("date"));

		DataPointId read = new DataPointIdReaderConverter().convert(written);
		assertEquals("test", read.getAccount());
		assertEquals(date, read.getDate());
	}
}
