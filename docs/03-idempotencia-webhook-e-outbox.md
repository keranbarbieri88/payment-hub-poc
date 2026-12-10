# Versões 0.3 & 0.4 — Idempotência, Máquina de Estados, Webhook HMAC-SHA256 e Transactional Outbox

**Projeto:** `payment-hub-poc`  
**Tags de Referência:** `v0.3-idempotency` · `v0.4-outbox-webhooks`  
**Escopo:** Persistência PostgreSQL com Flyway, cobrança idempotente (`POST /api/v1/payments`), máquina de estados em Java 21, webhook idempotente com validação HMAC-SHA256 (`POST /api/v1/webhooks/payments`) e despacho assíncrono via Transactional Outbox (`FOR UPDATE SKIP LOCKED`).

---

## 1. Decisões Arquiteturais (ADR-002)

1. **Portas de Saída Restritas ao Essencial (3 Ports):**
   - `PaymentGatewayPort` (v0.1): abstrai os adaptadores de adquirentes (`MALGA`, `NUPAY`, `PAYPAL`, `FIAP_LEGACY`, `STARTSE_LEGACY`).
   - `PaymentRepositoryPort` (v0.3/v0.4): abstrai a persistência transacional de `Payment`, `ProcessedWebhookEvent` e `OutboxEvent` com mappers explícitos (`toEntity` / `toDomain`) em `PaymentPersistenceAdapter`.
   - `OutboxPublisherPort` (v0.4): abstrai o despacho de eventos para os sistemas consumidores (LMS/matrícula), implementado em `LoggingOutboxPublisherAdapter`.
2. **Sem Transação Aberta Durante Chamada HTTP ao Gateway:**
   - Em `ProcessPaymentUseCase`, o registro `PROCESSING` é gravado no PostgreSQL antes da chamada ao `PaymentGatewayPort`. A chamada externa ocorre fora de transação longa, evitando esgotamento do pool de conexões (HikariCP).
3. **Java 21 Nativo na Máquina de Estados e Eventos:**
   - `PaymentStatus` (`enum` com `PROCESSING`, `APPROVED`, `PENDING_ACTION`, `FAILED`, `REFUNDED`) facilita o mapeamento JPA, enquanto `PaymentWebhookEvent` (`sealed interface`: `Approved`, `Failed`, `Refunded`) e `switch` exaustivos em `Payment` garantem segurança de compilação e bloqueiam transições inválidas.

---

## 2. Banco de Dados & Migrations (Flyway + PostgreSQL)

- **`docker-compose.yml`:** sobe `postgres:16-alpine` na porta `5432` (`payment_hub` / `payment_hub`).
- **`V1__create_payments_table.sql`:**
  - Tabela `payments` com valores monetários em `NUMERIC(19,2)`, `request_hash` (`VARCHAR(64)`), `version` (`@Version` para *optimistic locking*) e `CONSTRAINT uk_payments_tenant_idempotency UNIQUE (tenant_id, idempotency_key)`.
- **`V2__create_webhook_and_outbox_tables.sql`:**
  - Tabela `processed_webhook_events` com `CONSTRAINT uk_webhook_gateway_event UNIQUE (gateway, external_event_id)`.
  - Tabela `outbox_events` com `status` (`PENDING`, `SENT`, `FAILED`), `attempts`, `last_error` e índice `idx_outbox_pending_created (status, created_at)`.

---

## 3. Fluxos Implementados

### A. Cobrança Idempotente (`POST /api/v1/payments` — v0.3)
- **Headers obrigatórios:** `X-Tenant-Id` (*case-insensitive* via `TenantHeaderConverter`) e `Idempotency-Key`.
- **Canonicalização (`RequestHasher`):** gera SHA-256 sobre `tenant|method|basePrice(scale=2)|couponDiscount(scale=2)|installments`.
- **Tratamento dos 3 cenários de repetição em `ProcessPaymentUseCase`:**
  1. Mesmo `Idempotency-Key` com **hash divergente** → lança `DomainException` (**HTTP `422 Unprocessable Entity`**).
  2. Mesmo `Idempotency-Key` e mesmo hash ainda em **`PROCESSING`** → lança `IdempotencyConflictException` (**HTTP `409 Conflict`**).
  3. Mesmo `Idempotency-Key` e mesmo hash já **finalizado** (`APPROVED`, `PENDING_ACTION`, `FAILED`) → retorna a resposta salva (`HTTP 200 OK`, `replayed: true`) sem rechamar o gateway.
- **Condição de corrida:** requisições simultâneas que disputam o primeiro `INSERT` são capturadas pela constraint `uk_payments_tenant_idempotency` (`DataIntegrityViolationException`) e reavaliadas deterministicamente.

### B. Máquina de Estados & Webhook Idempotente (`POST /api/v1/webhooks/payments` — v0.4)
- **Assinatura HMAC-SHA256 (`HmacSignatureVerifier`):**
  - `WebhookController` recebe `@RequestBody String rawPayload` (bytes exatos da requisição) e o header `X-Webhook-Signature`.
  - Validação em tempo constante (`MessageDigest.isEqual`). Falha retorna `InvalidWebhookSignatureException` (**HTTP `401 Unauthorized`**).
- **Idempotência de Webhook (`ProcessWebhookUseCase`):**
  - Verifica `processed_webhook_events` antes de aplicar transição; se já processado (ou em caso de corrida capturada por `uk_webhook_gateway_event`), retorna `200 OK` (`duplicate: true`).
- **Transições Protegidas em `Payment`:**
  - `PROCESSING` / `PENDING_ACTION` → `APPROVED` ou `FAILED`.
  - `APPROVED` → `REFUNDED`.
  - Transições inválidas (ex.: `REFUNDED -> APPROVED` ou `APPROVED -> FAILED`) lançam `DomainException` (**HTTP `422`**), fazendo rollback da transação `@Transactional` (sem gravar `processed_webhook_events` nem `outbox_events`).

### C. Transactional Outbox (`FOR UPDATE SKIP LOCKED`)
- **Gravação Atômica:** tanto na aprovação síncrona via Cartão (`ProcessPaymentUseCase`) quanto na aprovação/estorno via Webhook (`ProcessWebhookUseCase`), o `OutboxEvent` (`PAYMENT_APPROVED` ou `PAYMENT_REFUNDED`) é gravado **na mesma transação `@Transactional`** da atualização do `Payment`.
- **Worker (`OutboxRelayWorker`):**
  - Executado via `@Scheduled` (`@EnableScheduling` em `PaymentHubApplication`, intervalo configurável em `outbox.relay.fixed-delay-ms`).
  - Executa consulta nativa `SELECT * FROM outbox_events WHERE status = 'PENDING' ORDER BY created_at ASC LIMIT 20 FOR UPDATE SKIP LOCKED`, evitando duplicidade entre múltiplas instâncias.
  - Despacha via `OutboxPublisherPort` e marca como `SENT`; em caso de erro, incrementa `attempts` e marca `FAILED` após `5` tentativas.

---

## 4. Cobertura de Testes Validada (`mvn test`: 28/28 Passando)

- **Unitários puros (JUnit 5, sem Spring):**
  - `TenantPolicyTest` (`5/5`), `PricingCalculatorTest` (`5/5`), `PaymentGatewayFactoryTest` (`2/2`), `RequestHasherTest` (`2/2`), `PaymentStateMachineTest` (`4/4`) e `HmacSignatureVerifierTest` (`2/2`).
- **Fatia Web (`@WebMvcTest`):**
  - `CheckoutControllerTest` (`3/3`).
- **Integração com PostgreSQL real (`@SpringBootTest` + Testcontainers `postgres:16-alpine` + Flyway):**
  - `ProcessPaymentIdempotencyIntegrationTest` (`3/3`): replay sem rechamar gateway (`times(1)`), divergência de payload (`422`) e concorrência em `PROCESSING` (`409`).
  - `WebhookAndOutboxIntegrationTest` (`2/2`): assinatura HMAC inválida (`401`), Pix `PENDING_ACTION -> APPROVED`, webhook duplicado idempotente, despacho via `OutboxRelayWorker`, estorno `APPROVED -> REFUNDED` e bloqueio de regressão `REFUNDED -> APPROVED` (`422`).
  - *(Compatibilidade Docker Engine moderno: `src/test/resources/docker-java.properties` com `api.version=1.44`).*
