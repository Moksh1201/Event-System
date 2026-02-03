package com.factory.service;

import com.factory.dto.StatsResponse;
import com.factory.dto.TopDefectLineResponse;
import com.factory.repository.EventRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {
    private final EventRepository eventRepository;

    public StatsService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public StatsResponse getStats(String machineId, Instant start, Instant end) {
        long eventsCount = eventRepository.countForStats(machineId, start, end);
        long defectsCount = eventRepository.sumDefectsForStats(machineId, start, end);
        double avgDefectRate = eventsCount == 0 ? 0.0 : (double) defectsCount / (double) eventsCount;
        String status = eventsCount == 0 ? "NO_DATA" : "OK";
        return new StatsResponse(eventsCount, defectsCount, avgDefectRate, status);
    }

    @Transactional(readOnly = true)
    public List<TopDefectLineResponse> getTopDefectLines(String factoryId, Instant from, Instant to, int limit) {
        long totalDefects = eventRepository.sumDefectsForFactory(factoryId, from, to);
        List<Object[]> rows = eventRepository.findTopDefectLines(factoryId, from, to, PageRequest.of(0, limit));
        List<TopDefectLineResponse> results = new ArrayList<>();
        for (Object[] row : rows) {
            String lineId = (String) row[0];
            long eventCount = ((Number) row[1]).longValue();
            long lineDefects = ((Number) row[2]).longValue();
            double percent = totalDefects == 0 ? 0.0 : (double) lineDefects / (double) totalDefects;
            results.add(new TopDefectLineResponse(lineId, lineDefects, eventCount, percent));
        }
        return results;
    }
}
