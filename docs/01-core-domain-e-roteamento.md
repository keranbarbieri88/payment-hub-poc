# Versão 0.1 — Núcleo de Domínio Puro e Roteamento Multi-Tenant

**Projeto:** `payment-hub-poc`  
**Stack:** Java 21 (nativo, sem Lombok) · Spring Boot 3.4.1 · JUnit 5  
**Escopo da v0.1:** Cenário 1 (Roteamento Multi-Tenant, Precificação e Adaptadores de Saída)

---

## 1. Contexto e Decisão Arquitetural (ADR-001)

### Decisão
Construir e validar o núcleo de negócio (`domain` + regras de orquestração em `application`) **100% em Java puro**, antes de expor qualquer endpoint REST (`CheckoutController`) ou adicionar mapeamentos de persistência JPA.

### Motivação
1. **Isolamento de Framework e Longevidade (Java 21 → 25 LTS):** O domínio financeiro não importa `jakarta.persistence`, `org.springframework.web` nem SDKs de adquirentes. O uso nativo de `record`, `enum` e `sealed interface` elimina dependências de *annotation processors* (como Lombok) que costumam gerar atrito em upgrades de JDK.
2. **Testabilidade Rápida e Determinística:** Toda regra comercial (desconto Pix, acúmulo de cupom, limite de parcelas, arredondamento em `BigDecimal` e roteamento de gateway) é validada com **JUnit 5 puro**, executando em milissegundos sem subir contexto Spring ou banco de dados.
3. **Arquitetura Hexagonal Enxuta:** Evitamos *over-engineering* limitando as interfaces de saída ao essencial (`PaymentGatewayPort` na v0.1) e mantendo os casos de uso (`QuoteCheckoutUseCase`) como classes diretas, sem interfaces redundantes.

---

## 2. Mapa de Classes Atuais

### `domain/model` e `domain/exception` (Java 100% puro)
| Classe / Tipo | Responsabilidade |
| :--- | :--- |
| `Tenant` | Enum dos *tenants* suportados no hub: `ALURA`, `FIAP`, `PM3`, `STARTSE`, `LUMINA`. |
| `PaymentMethod` | Enum dos meios de pagamento: `CREDIT_CARD`, `PIX`, `NUPAY`, `PAYPAL`. |
| `GatewayType` | Enum dos provedores/orquestradores: `MALGA`, `BRAINTREE`, `NUPAY`, `PAYPAL`, `FIAP_LEGACY`, `STARTSE_LEGACY`. |
| `TenantPolicy` | Enum declarativo que centraliza as regras comerciais e de roteamento por marca, validando meio permitido, limites de parcelas e selecionando o `GatewayType`. |
| `PricingCalculator` | Motor de cálculo financeiro em `BigDecimal` (`scale = 2`, `RoundingMode.HALF_UP`). Aplica cupom, regra condicional de desconto Pix e distribui eventuais centavos de resto na 1ª parcela. |
| `PriceQuote` | `record` imutável com o resumo da cotação (`subtotal`, `couponDiscount`, `pixDiscount`, `total`, `routedGateway` e lista de `Installment`). |
| `Installment` | `record` imutável representando cada parcela (`number`, `amount`). |
| `DomainException` | Exceção de domínio pura lançada para violações de regra de negócio (ex.: meio não permitido, parcelas acima do teto, cupom inválido). |

### `application/` (Orquestração e Portas)
| Classe / Tipo | Responsabilidade |
| :--- | :--- |
| `PaymentGatewayPort` | **Port de saída #1:** contrato único (`supports(GatewayType, PaymentMethod)` e `charge(GatewayChargeCommand)`) que desacopla o núcleo dos adquirentes. |
| `GatewayChargeCommand` | `record` com os dados mínimos de cobrança (`tenant`, `paymentMethod`, `amount`, `installments`, `idempotencyKey`). |
| `GatewayChargeResult` | `sealed interface` que modela os retornos possíveis (`Approved`, `PendingAction`, `Declined`) para uso seguro com *pattern matching*. |
| `PaymentGatewayFactory` | Resolve em runtime qual implementação de `PaymentGatewayPort` atende ao par `(GatewayType, PaymentMethod)` roteado pelo `TenantPolicy`. |
| `QuoteCheckoutUseCase` | Caso de uso direto (sem interface redundante) que executa `PricingCalculator.calculate(...)` e resolve o adaptador correspondente via `PaymentGatewayFactory`. |

### `infrastructure/adapter/out/gateway` (Adaptadores de Saída)
| Classe | Responsabilidade |
| :--- | :--- |
| `MalgaCreditCardGatewayAdapter` | Implementa `PaymentGatewayPort` para `(MALGA, CREDIT_CARD)`, simulando aprovação imediata (`Approved`). |
| `MalgaPixGatewayAdapter` | Implementa `PaymentGatewayPort` para `(MALGA, PIX)`, simulando retorno assíncrono com payload QR Code (`PendingAction`). |
| `NuPayGatewayAdapter` | Implementa `PaymentGatewayPort` para `(NUPAY, NUPAY)`, simulando URL de redirecionamento (`PendingAction`). |
| `PayPalGatewayAdapter` | Implementa `PaymentGatewayPort` para `(PAYPAL, PAYPAL)`, simulando URL de checkout (`PendingAction`). |
| `FiapLegacyGatewayAdapter` | Implementa `PaymentGatewayPort` para `(FIAP_LEGACY, CREDIT_CARD/PIX)`, representando o legado da FIAP antes da migração gradual (*Strangler Fig*) para `MALGA`. |
| `StartSeLegacyGatewayAdapter` | Implementa `PaymentGatewayPort` para `(STARTSE_LEGACY, CREDIT_CARD/PIX)`, representando a API legada da StartSe (`gatewayPayment: "C"`) antes da migração para `MALGA`. |

---

## 3. Regras de Negócio Cobertas (v0.1)

### Políticas Declaradas em `TenantPolicy`

| Tenant | Meios Permitidos | Desconto Pix | Pix Acumula com Cupom? | Parcelas Máx. (Cartão / NuPay) | Roteamento de Gateway |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **ALURA** | `CREDIT_CARD`, `PIX`, `NUPAY`, `PAYPAL` | `5%` (`0.05`) | Sim | `12x` / `24x` | Cartão & Pix → `MALGA`; NuPay → `NUPAY`; PayPal → `PAYPAL` |
| **FIAP** | `CREDIT_CARD`, `PIX`, `NUPAY` | `5%` (`0.05`) | Sim | `12x` / `18x` / `24x` | Cartão & Pix → `FIAP_LEGACY`; NuPay → `NUPAY` |
| **PM3** | `CREDIT_CARD`, `PIX`, `NUPAY` | `10%` (`0.10`) | Sim | `12x` / `24x` | Cartão & Pix → `MALGA`; NuPay → `NUPAY` |
| **STARTSE** | `CREDIT_CARD`, `PIX` | `5%` (`0.05`) | **Não** | `12x` / — | Cartão & Pix → `STARTSE_LEGACY` |
| **LUMINA** | `CREDIT_CARD` | `0%` | Não | `12x` / — | Cartão → `MALGA` |

### Fluxo de Atuação (`PricingCalculator` + `PaymentGatewayPort`)
1. `PricingCalculator.calculate(...)` valida `basePrice > 0`, consulta `TenantPolicy.forTenant(tenant)` e executa `validatePaymentMethodAndInstallments(method, installmentCount)`.
2. Aplica o desconto de cupom (rejeitando descontos `>= subtotal`) e calcula o desconto Pix apenas quando `method == PIX`, `pixDiscountRate > 0` e a política permite acúmulo com cupom (ex.: bloqueado na `STARTSE` quando há cupom).
3. Gera as parcelas dividindo o `total` com `RoundingMode.DOWN` e somando eventuais centavos de resto na **1ª parcela**, garantindo que `sum(installments) == total`.
4. `QuoteCheckoutUseCase` obtém o `routedGateway` da cotação e aciona `PaymentGatewayFactory.resolve(gateway, method)` para localizar o `PaymentGatewayPort` adequado.

### Cobertura de Testes (JUnit 5 Puro — `mvn test`)
- `TenantPolicyTest` (3 testes): roteamento da Alura, bloqueio de Pix/NuPay na Lumina e limites de parcelamento por meio.
- `PricingCalculatorTest` (5 testes): Pix 5% + cupom na Alura, Pix 10% na PM3, bloqueio de Pix com cupom na StartSe, ajuste exato de centavos em `100.00 / 3` e rejeição de cupom inválido.
- `PaymentGatewayFactoryTest` (2 testes): resolução dos 4 adaptadores registrados e `DomainException` para combinação não registrada (`BRAINTREE`).

---

## 4. Próximo Passo Planejado (v0.2)

Adicionar o **Driving Adapter** HTTP (`infrastructure/adapter/in/web/`):
- `CheckoutController`: exposição do endpoint de cotação/checkout recebendo `record` de requisição com Jakarta Bean Validation e convertendo diretamente para os parâmetros do caso de uso (sem camadas extras de DTO).
- `GlobalExceptionHandler` (`@RestControllerAdvice`): tradução padronizada de `DomainException` (ex.: `422 Unprocessable Entity` / `400 Bad Request`) e erros de validação para testes de ponta a ponta via Postman/cURL, preparando o terreno para o **Cenário 2 (Idempotência com PostgreSQL + Flyway + Testcontainers)**.
