package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface SpringDataPaymentRepository extends JpaRepository<PaymentJpaEntity, UUID> {

    Optional<PaymentJpaEntity> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey);

    Optional<PaymentJpaEntity> findByRoutedGatewayAndExternalTransactionId(
            GatewayType routedGateway,
            String externalTransactionId
    );
}
