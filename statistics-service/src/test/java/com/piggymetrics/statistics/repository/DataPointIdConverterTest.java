package com.piggymetrics.statistics.repository;

import static org.junit.Assert.assertEquals;

import java.util.Date;

import org.junit.Test;

import com.mongodb.DBObject;
import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import com.piggymetrics.statistics.repository.converter.DataPointIdReaderConverter;
import com.piggymetrics.statistics.repository.converter.DataPointIdWriterConverter;

/**
 * The converters use the legacy {@code com.mongodb.DBObject} API; this test is expected to need an update
 * when the Mongo driver is upgraded (hop 1).
 */
public class DataPointIdConverterTest {

	@Test
	public void shouldWriteAndReadBack() {
		Date date = new Date();
		DataPointId id = new DataPointId("test", date);

		DBObject written = new DataPointIdWriterConverter().convert(id);
		assertEquals("test", written.get("account"));
		assertEquals(date, written.get("date"));

		DataPointId read = new DataPointIdReaderConverter().convert(written);
		assertEquals("test", read.getAccount());
		assertEquals(date, read.getDate());
	}
}
