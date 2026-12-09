package com.alun.paymenthub.application.port.out;

import com.alun.paymenthub.domain.model.OutboxEvent;

/**
 * Essential output port #3: dispatches outbox events to downstream enrollment/LMS consumers.
 */
public interface OutboxPublisherPort {

    void publish(OutboxEvent event);
}
