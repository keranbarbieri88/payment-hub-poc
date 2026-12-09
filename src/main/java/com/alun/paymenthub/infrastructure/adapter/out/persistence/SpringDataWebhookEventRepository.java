package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.domain.model.GatewayType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface SpringDataWebhookEventRepository extends JpaRepository<ProcessedWebhookEventJpaEntity, UUID> {

    boolean existsByGatewayAndExternalEventId(GatewayType gateway, String externalEventId);
}
