package com.piggymetrics.statistics.repository;

import com.piggymetrics.statistics.domain.timeseries.DataPoint;
import com.piggymetrics.statistics.domain.timeseries.DataPointId;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DataPointRepository extends CrudRepository<DataPoint, DataPointId> {

	// Explicit query: DataPointId is converted by custom converters (a simple type for Spring Data 3), so the derived
	// property path "id.account" can no longer be resolved.
	@Query("{ '_id.account' : ?0 }")
	List<DataPoint> findByIdAccount(String account);

}
