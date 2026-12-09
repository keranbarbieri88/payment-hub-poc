package com.alun.paymenthub.infrastructure.adapter.out.outbox;

import com.alun.paymenthub.application.port.out.OutboxPublisherPort;
import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.model.OutboxEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Lightweight scheduled worker that claims PENDING outbox events with FOR UPDATE SKIP LOCKED
 * and dispatches them via OutboxPublisherPort.
 */
@Component
public class OutboxRelayWorker {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayWorker.class);
    private static final int BATCH_SIZE = 20;
    private static final int MAX_ATTEMPTS = 5;

    private final PaymentRepositoryPort paymentRepository;
    private final OutboxPublisherPort outboxPublisher;

    public OutboxRelayWorker(
            PaymentRepositoryPort paymentRepository,
            OutboxPublisherPort outboxPublisher
    ) {
        this.paymentRepository = paymentRepository;
        this.outboxPublisher = outboxPublisher;
    }

    @Scheduled(fixedDelayString = "${outbox.relay.fixed-delay-ms:5000}")
    @Transactional
    public int relayPendingEvents() {
        List<OutboxEvent> batch = paymentRepository.claimPendingOutboxEvents(BATCH_SIZE);
        for (OutboxEvent event : batch) {
            try {
                outboxPublisher.publish(event);
                event.markSent();
            } catch (Exception ex) {
                log.warn("Failed to publish outbox event id={} attempt={}", event.id(), event.attempts() + 1, ex);
                event.recordFailure(ex.getMessage(), MAX_ATTEMPTS);
            }
            paymentRepository.saveOutboxEvent(event);
        }
        return batch.size();
    }
}
