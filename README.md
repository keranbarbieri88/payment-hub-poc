# Payment Hub PoC — Grupo Alun

PoC de um **Payment Hub Multi-Tenant** em **Java 21 nativo + Spring Boot 3.4.1** para unificar o núcleo financeiro das marcas do Grupo Alun (**Alura, FIAP, PM3, StartSe e Lumina**), estruturada como guia técnico para *live coding* e discussões de arquitetura.

---

## Arquitetura Hexagonal Enxuta (Ports & Adapters)

```text
+-----------------------------------------------------------------------------------+
|                               DRIVING ADAPTERS (IN)                               |
|  - CheckoutController   (POST /api/v1/checkout/quote)                             |
|  - PaymentController    (POST /api/v1/payments)                                   |
|  - WebhookController    (POST /api/v1/webhooks/payments)                          |
|  - OutboxRelayWorker    (@Scheduled FOR UPDATE SKIP LOCKED)                       |
+-----------------------------------------+-----------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                            CORE: APPLICATION & DOMAIN                             |
|                                                                                   |
|  Use Cases (classes diretas):                                                     |
|    QuoteCheckoutUseCase  |  ProcessPaymentUseCase  |  ProcessWebhookUseCase       |
|                                                                                   |
|  Domínio Puro (100% Java 21, sem Spring/JPA/Lombok):                              |
|    TenantPolicy · PricingCalculator (BigDecimal) · RequestHasher (SHA-256)        |
|    Payment (State Machine + switch exaustivo) · PaymentWebhookEvent (sealed)      |
|    OutboxEvent · HmacSignatureVerifier (tempo constante)                          |
+-------+---------------------------------+---------------------------------+-------+
        |                                 |                                 |
        v (Port #1)                       v (Port #2)                       v (Port #3)
+-------------------+           +--------------------+            +---------------------+
|PaymentGatewayPort |           |PaymentRepositoryPort|           | OutboxPublisherPort |
+---------+---------+           +---------+----------+            +----------+----------+
          |                               |                                  |
          v                               v                                  v
+-------------------+           +--------------------+            +---------------------+
| Gateway Adapters  |           |Persistence Adapter |            |  Outbox Publisher   |
| - Malga (CC/Pix)  |           | - PaymentJpaEntity |            | - LoggingOutbox     |
| - NuPay / PayPal  |           | - ProcessedWebhook |            |   PublisherAdapter  |
| - FiapLegacy      |           | - OutboxEventJpa   |            |   (simula LMS/ERP)  |
| - StartSeLegacy   |           |   (PostgreSQL +    |            +---------------------+
+-------------------+           |    Flyway V1/V2)   |
                                +--------------------+
```

### Decisões-Chave de Engenharia
- **Domínio 100% isolado:** `domain/` não importa `jakarta.persistence`, `springframework` nem Lombok (usa `record`, `enum` e `sealed interface` nativos do Java 21).
- **Idempotência ACID:** `UNIQUE(tenant_id, idempotency_key)` + `request_hash` (SHA-256). Grava `PROCESSING` antes de chamar o gateway **fora** da transação de banco (`422` se payload divergir, `409` se ainda em processamento, `200` no replay).
- **Webhook Idempotente + Transactional Outbox:** validação HMAC-SHA256 em tempo constante (`401` se inválida), deduplicação via `UNIQUE(gateway, external_event_id)` e gravação atômica de `Payment` + `OutboxEvent` na mesma `@Transactional`, consumida com `SELECT ... FOR UPDATE SKIP LOCKED`.

---

## Regras Multi-Tenant e Estratégia *Strangler Fig*

| Tenant | Meios Permitidos | Desconto Pix | Pix + Cupom? | Parcelas Cartão | Gateway Roteado |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **ALURA** | `CREDIT_CARD`, `PIX`, `NUPAY`, `PAYPAL` | `5%` | Sim | `1..12x` | `MALGA` (CC/Pix), `NUPAY`, `PAYPAL` |
| **PM3** | `CREDIT_CARD`, `PIX`, `NUPAY` | `10%` | Sim | `1..12x` | `MALGA` (CC/Pix), `NUPAY` |
| **STARTSE** | `CREDIT_CARD`, `PIX` | `5%` | **Não** | `1..12x` | `STARTSE_LEGACY` |
| **FIAP** | `CREDIT_CARD`, `PIX`, `NUPAY` | `5%` | Sim | **`1, 12, 18, 24x`** | `FIAP_LEGACY` (CC/Pix), `NUPAY` |
| **LUMINA** | `CREDIT_CARD` | `0%` | Não | `1..12x` | `MALGA` |

> **Estratégia *Strangler Fig*:** `STARTSE` e `FIAP` operam isolados em `StartSeLegacyGatewayAdapter` e `FiapLegacyGatewayAdapter`. A migração gradual dessas marcas para a `MALGA` exige apenas alterar a configuração declarativa em `TenantPolicy`, sem modificar regras de domínio, casos de uso ou controllers.

---

## Como Executar

### 1. Subir o PostgreSQL (Docker Compose)
```bash
docker compose up -d
```

### 2. Rodar os 28 Testes (Unitários + `@WebMvcTest` + Testcontainers)
*(Requer Docker ativo para os 5 testes de integração em PostgreSQL real; `src/test/resources/docker-java.properties` já configura `api.version=1.44`)*
```bash
mvn test
```

### 3. Subir a Aplicação Localmente
```bash
mvn spring-boot:run
```

---

## Exemplos `curl` Prontos

### 1. Cotação Multi-Tenant (`POST /api/v1/checkout/quote`)
*Exemplo: StartSe com cupom (bloqueia desconto Pix e roteia para `STARTSE_LEGACY`)*
```bash
curl -X POST http://localhost:8080/api/v1/checkout/quote \
  -H "Content-Type: application/json" \
  -H "X-Tenant-Id: startse" \
  -d '{"paymentMethod":"PIX","basePrice":6000.00,"couponDiscount":3000.60,"installments":1}'
```

### 2. Cobrança Idempotente (`POST /api/v1/payments`)
*Exemplo: Alura via Pix (gera pagamento `PENDING_ACTION` com `externalTransactionId`)*
```bash
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "X-Tenant-Id: alura" \
  -H "Idempotency-Key: order-alura-001" \
  -d '{"paymentMethod":"PIX","basePrice":1464.00,"couponDiscount":292.80,"installments":1}'
```
- Repetir com a **mesma chave e mesmo payload** → `200 OK` (`"replayed": true`, sem rechamar o gateway).
- Repetir com a **mesma chave e payload diferente** → `422 Unprocessable Entity`.

### 3. Webhook Assinado com HMAC-SHA256 (`POST /api/v1/webhooks/payments`)
Substitua `<EXTERNAL_TX_ID>` pelo `externalTransactionId` retornado no passo 2 e gere a assinatura com o segredo padrão (`alun-dev-webhook-secret`):
```bash
PAYLOAD='{"gateway":"MALGA","externalEventId":"evt-pix-001","externalTransactionId":"<EXTERNAL_TX_ID>","status":"APPROVED"}'
SIG=$(printf '%s' "$PAYLOAD" | openssl dgst -sha256 -hmac "alun-dev-webhook-secret" | awk '{print $2}')

curl -X POST http://localhost:8080/api/v1/webhooks/payments \
  -H "Content-Type: application/json" \
  -H "X-Webhook-Signature: $SIG" \
  -d "$PAYLOAD"
```
*(Em seguida, o `OutboxRelayWorker` despacha o evento `PAYMENT_APPROVED` para o `OutboxPublisherPort` e marca o registro como `SENT`.)*

---

## Documentação Complementar (ADRs & Marcos)
- [docs/01-core-domain-e-roteamento.md](docs/01-core-domain-e-roteamento.md) — Núcleo de domínio puro, `TenantPolicy` e adaptadores de gateway (`v0.1` / `v0.2`).
- [docs/02-web-adapter-e-legados.md](docs/02-web-adapter-e-legados.md) — Driving Adapter REST, planos fechados FIAP e estratégia *Strangler Fig* (`v0.2`).
- [docs/03-idempotencia-webhook-e-outbox.md](docs/03-idempotencia-webhook-e-outbox.md) — Idempotência SHA-256, máquina de estados, webhook HMAC e Transactional Outbox (`v0.3` / `v0.4`).
