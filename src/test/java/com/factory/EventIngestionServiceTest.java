package com.factory;

import com.factory.dto.BatchResponse;
import com.factory.dto.EventRequest;
import com.factory.dto.StatsResponse;
import com.factory.model.EventEntity;
import com.factory.repository.EventRepository;
import com.factory.service.EventIngestionService;
import com.factory.service.StatsService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class EventIngestionServiceTest {

    @Autowired
    private EventIngestionService eventIngestionService;

    @Autowired
    private StatsService statsService;

    @Autowired
    private EventRepository eventRepository;

    @BeforeEach
    void setup() {
        eventRepository.deleteAll();
    }

    @AfterEach
    void cleanup() {
        eventRepository.deleteAll();
    }

    @Test
    void duplicatePayloadIsDeduped() {
        EventRequest request = baseEvent("evt-1");
        BatchResponse first = eventIngestionService.ingestBatch(List.of(request));
        BatchResponse second = eventIngestionService.ingestBatch(List.of(request));

        Assertions.assertEquals(1, first.getAccepted());
        Assertions.assertEquals(1, second.getDeduped());
        Assertions.assertEquals(1, eventRepository.count());
    }

    @Test
    void differentPayloadNewerReceivedTimeUpdates() throws Exception {
        EventRequest request = baseEvent("evt-2");
        eventIngestionService.ingestBatch(List.of(request));
        Thread.sleep(5);
        EventRequest updated = baseEvent("evt-2");
        updated.setPayloadHash("payload-2");
        updated.setDefectCount(9);

        BatchResponse response = eventIngestionService.ingestBatch(List.of(updated));
        EventEntity entity = eventRepository.findById("evt-2").orElseThrow();

        Assertions.assertEquals(1, response.getUpdated());
        Assertions.assertEquals("payload-2", entity.getPayloadHash());
        Assertions.assertEquals(9, entity.getDefectCount());
    }

    @Test
    void olderReceivedTimeIsIgnored() {
        Instant now = Instant.now();
        EventEntity existing = new EventEntity(
                "evt-3",
                now.minusSeconds(60),
                now.plusSeconds(60),
                "factoryA:line1",
                1000,
                1,
                "payload-old"
        );
        eventRepository.save(existing);

        EventRequest request = baseEvent("evt-3");
        request.setPayloadHash("payload-new");
        BatchResponse response = eventIngestionService.ingestBatch(List.of(request));

        EventEntity entity = eventRepository.findById("evt-3").orElseThrow();
        Assertions.assertEquals(1, response.getDeduped());
        Assertions.assertEquals("payload-old", entity.getPayloadHash());
    }

    @Test
    void invalidDurationIsRejected() {
        EventRequest request = baseEvent("evt-4");
        request.setDurationMs(-5);

        BatchResponse response = eventIngestionService.ingestBatch(List.of(request));

        Assertions.assertEquals(1, response.getRejected());
        Assertions.assertEquals(0, eventRepository.count());
    }

    @Test
    void futureEventIsRejected() {
        EventRequest request = baseEvent("evt-5");
        request.setEventTime(Instant.now().plus(Duration.ofMinutes(16)));

        BatchResponse response = eventIngestionService.ingestBatch(List.of(request));

        Assertions.assertEquals(1, response.getRejected());
        Assertions.assertEquals(0, eventRepository.count());
    }

    @Test
    void defectCountMinusOneIsIgnoredInStats() {
        Instant start = Instant.now().minus(Duration.ofHours(1));
        Instant end = Instant.now().plus(Duration.ofHours(1));

        EventEntity unknown = new EventEntity(
                "evt-6",
                Instant.now(),
                Instant.now(),
                "factoryA:line1",
                1000,
                -1,
                "payload-a"
        );
        EventEntity known = new EventEntity(
                "evt-7",
                Instant.now(),
                Instant.now(),
                "factoryA:line1",
                1000,
                3,
                "payload-b"
        );
        eventRepository.saveAll(List.of(unknown, known));

        StatsResponse stats = statsService.getStats("factoryA:line1", start, end);

        Assertions.assertEquals(1, stats.getEventsCount());
        Assertions.assertEquals(3, stats.getDefectsCount());
    }

    @Test
    void timeWindowIsStartInclusiveEndExclusive() {
        Instant start = Instant.now().minusSeconds(60);
        Instant end = Instant.now().plusSeconds(60);

        EventEntity startEvent = new EventEntity(
                "evt-8",
                start,
                Instant.now(),
                "factoryA:line1",
                1000,
                2,
                "payload-c"
        );
        EventEntity endEvent = new EventEntity(
                "evt-9",
                end,
                Instant.now(),
                "factoryA:line1",
                1000,
                4,
                "payload-d"
        );
        eventRepository.saveAll(List.of(startEvent, endEvent));

        StatsResponse stats = statsService.getStats("factoryA:line1", start, end);

        Assertions.assertEquals(1, stats.getEventsCount());
        Assertions.assertEquals(2, stats.getDefectsCount());
    }

    @Test
    void concurrentIngestionDedupesSafely() throws Exception {
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Callable<BatchResponse>> tasks = new ArrayList<>();
        String payloadHash = "payload-concurrent";

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                startLatch.await(2, TimeUnit.SECONDS);
                EventRequest request = baseEvent("evt-10", payloadHash);
                return eventIngestionService.ingestBatch(List.of(request));
            });
        }

        List<Future<BatchResponse>> futures = new ArrayList<>();
        for (Callable<BatchResponse> task : tasks) {
            futures.add(executor.submit(task));
        }
        startLatch.countDown();

        for (Future<BatchResponse> future : futures) {
            future.get(2, TimeUnit.SECONDS);
        }

        executor.shutdown();
        executor.awaitTermination(2, TimeUnit.SECONDS);

        Assertions.assertEquals(1, eventRepository.count());
    }

    private EventRequest baseEvent(String eventId) {
        return baseEvent(eventId, "payload-" + UUID.randomUUID());
    }

    private EventRequest baseEvent(String eventId, String payloadHash) {
        EventRequest request = new EventRequest();
        request.setEventId(eventId);
        request.setEventTime(Instant.now());
        request.setMachineId("factoryA:line1");
        request.setDurationMs(1000);
        request.setDefectCount(2);
        request.setPayloadHash(payloadHash);
        return request;
    }
}
