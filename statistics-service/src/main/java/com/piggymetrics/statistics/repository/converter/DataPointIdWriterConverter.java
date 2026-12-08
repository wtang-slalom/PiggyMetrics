package com.piggymetrics.statistics.repository.converter;

import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import org.bson.Document;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
public class DataPointIdWriterConverter implements Converter<DataPointId, Document> {

	@Override
	public Document convert(DataPointId id) {

		Document object = new Document();

		object.put("date", id.getDate());
		object.put("account", id.getAccount());

		return object;
	}
}
