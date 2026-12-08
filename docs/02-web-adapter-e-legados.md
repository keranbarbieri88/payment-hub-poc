# Versão 0.2 — Driving Adapter REST, Gateways Legados e Planos Fechados FIAP

**Projeto:** `payment-hub-poc`  
**Tag de Referência:** `v0.2-web-adapter`  
**Escopo da v0.2:** Exposição REST (`CheckoutController` + `GlobalExceptionHandler`), isolamento de gateways legados (*Strangler Fig*) e planos fechados de parcelamento da FIAP.

---

## 1. Driving Adapter REST (`infrastructure/adapter/in/web`)

| Classe / Record | Responsabilidade |
| :--- | :--- |
| `QuoteRequest` | `record` de entrada com Jakarta Bean Validation (`@NotNull` em `paymentMethod` e `basePrice`, `@DecimalMin("0.01")` e `@Min(1)` em `installments`). |
| `CheckoutController` | Expõe `POST /api/v1/checkout/quote`, recebendo `X-Tenant-Id` no header (`Tenant`) e `QuoteRequest` no body, convertendo diretamente para os parâmetros de `QuoteCheckoutUseCase.quote(...)` sem camadas intermediárias de DTO. |
| `GlobalExceptionHandler` | `@RestControllerAdvice` que traduz `DomainException` para **HTTP 422 Unprocessable Entity** (`Business Rule Violation`) e erros de validação/header/JSON inválido para **HTTP 400 Bad Request**, retornando `ErrorResponse(timestamp, status, error, message)`. |
| `CheckoutControllerTest` | Teste de fatia web (`@WebMvcTest(CheckoutController.class)`) validando os fluxos `200 OK`, `422 Unprocessable Entity` e `400 Bad Request` (`15/15` testes passando no `mvn test`). |

> **Nota temporária de execução:** Em `application.yml`, `DataSourceAutoConfiguration`, `HibernateJpaAutoConfiguration` e `FlywayAutoConfiguration` permanecem excluídos temporariamente na v0.2 para permitir execução direta via `mvn spring-boot:run` e validação no Postman antes da entrada do banco PostgreSQL no Cenário 2.

---

## 2. Evolução de Domínio e Estratégia *Strangler Fig*

### Planos Fechados de Parcelamento (`TenantPolicy`)
Substituímos `int maxCreditCardInstallments` por `Set<Integer> allowedCreditCardInstallments`:
- **ALURA, PM3, STARTSE e LUMINA:** `Set.of(1..12)` parcelas no cartão de crédito.
- **FIAP:** `Set.of(1, 12, 18, 24)` — reflete os planos fechados de Pós-Tech/MBA, rejeitando parcelamentos intermediários não ofertados (ex.: `15x` lança `DomainException` → HTTP `422`).

### Gateways Legados (`GatewayType` + Adapters)
Como a análise passiva mostrou que **StartSe** (`gatewayPayment: "C"`) e **FIAP Pós-Tech/MBA/Graduação** ainda operam atrás de *gates* próprios (diferente de Alura, PM3 e Lumina, que já expõem **Malga**), foram adicionados:
- `GatewayType.FIAP_LEGACY` → `FiapLegacyGatewayAdapter`
- `GatewayType.STARTSE_LEGACY` → `StartSeLegacyGatewayAdapter`

Essa modelagem aplica o **Open/Closed Principle** e a estratégia **Strangler Fig**: no futuro, migrar StartSe ou FIAP para a `MALGA` exigirá apenas alterar a entrada declarativa em `TenantPolicy`, sem modificar `PricingCalculator`, `QuoteCheckoutUseCase` ou o `CheckoutController`.

---

## 3. Cenários Validados via Postman (`POST /api/v1/checkout/quote`)

1. **Alura — Pix 5% OFF + Cupom (`200 OK`)**
   - `X-Tenant-Id: ALURA` | `paymentMethod: "PIX"`, `basePrice: 1464.00`, `couponDiscount: 292.80`, `installments: 1`
   - Retorno: `routedGateway: "MALGA"`, `adapterName: "MalgaPixGatewayAdapter"`, `pixDiscount: 58.56`, `total: 1112.64`.
2. **StartSe — Bloqueio de Pix com Cupom + Gateway Legado (`200 OK`)**
   - `X-Tenant-Id: STARTSE` | `paymentMethod: "PIX"`, `basePrice: 6000.00`, `couponDiscount: 3000.60`, `installments: 1`
   - Retorno: `routedGateway: "STARTSE_LEGACY"`, `adapterName: "StartSeLegacyGatewayAdapter"`, `pixDiscount: 0.00`, `total: 2999.40`.
3. **Lumina — Pix bloqueado (`422 Unprocessable Entity`)**
   - `X-Tenant-Id: LUMINA` | `paymentMethod: "PIX"`, `basePrice: 1188.00`, `installments: 1`
   - Retorno: HTTP `422` (`Payment method PIX is not allowed for tenant LUMINA`).
4. **FIAP — Planos fechados no Cartão (`200 OK` vs `422`)**
   - `X-Tenant-Id: FIAP` | `CREDIT_CARD` em `18x` ou `24x` → `200 OK` (`FIAP_LEGACY` / `FiapLegacyGatewayAdapter`); `15x` → HTTP `422`.

---

## 4. Próximo Passo Planejado (v0.3 — Cenário 2)

Remover a exclusão temporária do `DataSource` em `application.yml` e implementar **Idempotência na Cobrança**:
- Persistência PostgreSQL + migrations **Flyway** (`payments` com `UNIQUE(tenant_id, idempotency_key)` e `request_hash` SHA-256).
- Fluxo transacional seguro: gravação `PROCESSING` → chamada ao gateway fora da transação longa → atualização de resultado, retornando `422` em divergência de payload e `409` em requisição concorrente ainda em processamento.
- Testes de integração com **Testcontainers** (`PostgreSQLContainer`).
