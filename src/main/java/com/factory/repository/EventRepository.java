package com.factory.repository;

import com.factory.model.EventEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface EventRepository extends JpaRepository<EventEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EventEntity e where e.eventId = :eventId")
    Optional<EventEntity> findByIdForUpdate(@Param("eventId") String eventId);

    @Query("select count(e) from EventEntity e where e.machineId = :machineId and e.eventTime >= :start and e.eventTime < :end and e.defectCount >= 0")
    long countForStats(@Param("machineId") String machineId,
                       @Param("start") Instant start,
                       @Param("end") Instant end);

    @Query("select coalesce(sum(e.defectCount),0) from EventEntity e where e.machineId = :machineId and e.eventTime >= :start and e.eventTime < :end and e.defectCount >= 0")
    long sumDefectsForStats(@Param("machineId") String machineId,
                            @Param("start") Instant start,
                            @Param("end") Instant end);

    @Query("select e.machineId, count(e), coalesce(sum(e.defectCount),0) from EventEntity e "
            + "where e.machineId like concat(:factoryId,':%') and e.eventTime >= :from and e.eventTime < :to "
            + "and e.defectCount >= 0 group by e.machineId order by sum(e.defectCount) desc")
    List<Object[]> findTopDefectLines(@Param("factoryId") String factoryId,
                                      @Param("from") Instant from,
                                      @Param("to") Instant to,
                                      Pageable pageable);

    @Query("select coalesce(sum(e.defectCount),0) from EventEntity e "
            + "where e.machineId like concat(:factoryId,':%') and e.eventTime >= :from and e.eventTime < :to "
            + "and e.defectCount >= 0")
    long sumDefectsForFactory(@Param("factoryId") String factoryId,
                              @Param("from") Instant from,
                              @Param("to") Instant to);
}
