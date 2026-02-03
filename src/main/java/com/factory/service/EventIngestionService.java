package com.factory.service;
import com.factory.dto.BatchResponse;
import com.factory.dto.EventRequest;
import com.factory.dto.Rejection;
import com.factory.model.EventEntity;
import com.factory.repository.EventRepository;
import com.factory.util.EventValidator;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestionService {
    private final EventRepository eventRepository;
    private final Object[] locks;

    public EventIngestionService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
        this.locks = new Object[1024];
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
    }

    @Transactional
    public BatchResponse ingestBatch(List<EventRequest> requests) {
        BatchResponse response = new BatchResponse();
        if (requests == null || requests.isEmpty()) {
            return response;
        }

        for (EventRequest request : requests) {
            if (request == null) {
                response.addRejection(new Rejection(null, "event is required"));
                continue;
            }
            String eventId = request.getEventId();
            if (eventId == null || eventId.isBlank()) {
                response.addRejection(new Rejection(null, "eventId is required"));
                continue;
            }
            Object lock = locks[Math.floorMod(eventId.hashCode(), locks.length)];
            synchronized (lock) {
                processEvent(request, response);
            }
        }

        return response;
    }

    private void processEvent(EventRequest request, BatchResponse response) {
        Instant receivedTime = Instant.now();
        Optional<String> validationError = EventValidator.validate(request, receivedTime);
        if (validationError.isPresent()) {
            response.addRejection(new Rejection(request.getEventId(), validationError.get()));
            return;
        }

        Optional<EventEntity> existingOpt = eventRepository.findByIdForUpdate(request.getEventId());
        if (existingOpt.isEmpty()) {
            EventEntity entity = new EventEntity(
                    request.getEventId(),
                    request.getEventTime(),
                    receivedTime,
                    request.getMachineId(),
                    request.getDurationMs(),
                    request.getDefectCount(),
                    request.getPayloadHash()
            );
            eventRepository.save(entity);
            response.incrementAccepted();
            return;
        }

        EventEntity existing = existingOpt.get();
        if (existing.getPayloadHash().equals(request.getPayloadHash())) {
            response.incrementDeduped();
            return;
        }

        if (receivedTime.isAfter(existing.getReceivedTime())) {
            existing.setEventTime(request.getEventTime());
            existing.setReceivedTime(receivedTime);
            existing.setMachineId(request.getMachineId());
            existing.setDurationMs(request.getDurationMs());
            existing.setDefectCount(request.getDefectCount());
            existing.setPayloadHash(request.getPayloadHash());
            response.incrementUpdated();
        } else {
            response.incrementDeduped();
        }
    }
}
