package com.factory.controller;

import com.factory.dto.BatchResponse;
import com.factory.dto.EventRequest;
import com.factory.dto.StatsResponse;
import com.factory.dto.TopDefectLineResponse;
import com.factory.service.EventIngestionService;
import com.factory.service.StatsService;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping
public class EventController {
    private final EventIngestionService eventIngestionService;
    private final StatsService statsService;

    public EventController(EventIngestionService eventIngestionService, StatsService statsService) {
        this.eventIngestionService = eventIngestionService;
        this.statsService = statsService;
    }

    @PostMapping("/events/batch")
    public ResponseEntity<BatchResponse> ingestBatch(@RequestBody List<EventRequest> requests) {
        BatchResponse response = eventIngestionService.ingestBatch(requests);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> getStats(
            @RequestParam String machineId,
            @RequestParam Instant start,
            @RequestParam Instant end
    ) {
        if (!start.isBefore(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "start must be before end");
        }
        return ResponseEntity.ok(statsService.getStats(machineId, start, end));
    }

    @GetMapping("/stats/top-defect-lines")
    public ResponseEntity<List<TopDefectLineResponse>> getTopDefectLines(
            @RequestParam String factoryId,
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(defaultValue = "10") int limit
    ) {
        if (!from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be before to");
        }
        int safeLimit = limit <= 0 ? 10 : Math.min(limit, 1000);
        return ResponseEntity.ok(statsService.getTopDefectLines(factoryId, from, to, safeLimit));
    }
}
