package com.alun.paymenthub.infrastructure.adapter.out.outbox;

import com.alun.paymenthub.application.port.out.OutboxPublisherPort;
import com.alun.paymenthub.domain.model.OutboxEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Simulated downstream LMS/enrollment event publisher (Outbox Port #3 adapter).
 */
@Component
public class LoggingOutboxPublisherAdapter implements OutboxPublisherPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingOutboxPublisherAdapter.class);

    @Override
    public void publish(OutboxEvent event) {
        log.info("Dispatching outbox event id={} type={} tenant={} aggregateId={} payload={}",
                event.id(), event.eventType(), event.tenant(), event.aggregateId(), event.payload());
    }
}
