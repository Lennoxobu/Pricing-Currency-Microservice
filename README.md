# Pricing & Currency Microservice

A domain-driven microservice for managing vote pricing policies, promotional coupons, and currency conversions within the Golibe FX platform.

## Overview

This service owns:
- **Pricing policies** — configurable vote-price rules per edition/event with lifecycle management (create, activate, deactivate, soft-delete)
- **Promotions** — coupon creation, validation, discount calculation, and redemption tracking
- **Currency conversion** — real-time exchange rate management and money conversion across supported currencies

---

## Architecture

The project follows **Hexagonal Architecture** (Ports & Adapters) with **Domain-Driven Design** and an **Event-Driven** approach.

```
┌──────────────────────────────────────────────────┐
│                  infrastructure                   │  ← Adapters (DB, Kafka, HTTP, etc.)
│  ┌────────────────────────────────────────────┐  │
│  │               application                  │  │  ← Use cases, input/output ports
│  │  ┌──────────────────────────────────────┐  │  │
│  │  │               domain                 │  │  │  ← Aggregates, entities, value objects,
│  │  │                                      │  │  │    domain events, specifications
│  │  └──────────────────────────────────────┘  │  │
│  └────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────┘
```

**Key design principles:**
- Domain layer has **zero infrastructure dependencies** — pure Java 17 with no framework imports
- All state changes go through the `PricingPolicy` aggregate root
- Domain events are recorded in-memory and pulled by the application layer for publishing
- Specification pattern enforces business invariants (currency allowance, coupon validity, vote price constraints)
- Always-valid value objects — illegal state is unrepresentable

---

## Module Structure

```
pricing_currency_microservice/
├── domain/               # Core business logic — no framework dependencies
│   ├── aggregate/        # PricingPolicy (aggregate root)
│   ├── entity/           # Coupons
│   ├── event/            # 13 domain events
│   ├── exception/        # 6 typed domain exceptions
│   ├── service/          # PricingPolicyService, PromotionApplicationService,
│   │                     # CurrencyConversionService, ExchangeRateStore
│   ├── specification/    # CurrencyAllowed, CouponValid, VotePrice,
│   │                     # CouponPolicyConsistency
│   └── vo/               # Money, VotePrice, DomainCurrency, CouponId,
│                         # PricingPolicyId, EditionId, EventId, ...
│
├── application/          # Orchestration and port definitions
│   ├── in/               # Input ports (reactive implementations)
│   ├── out/              # Output ports (repository, event publisher, forex, time)
│   └── usecases/         # PricingPolicyManagementUsecaseReactive,
│                         # PromotionManagementUsecaseInputReactive,
│                         # ExchangeRateRefreshService
│
└── infrastructure/       # Adapters (persistence, messaging, HTTP) — in progress
```

---

## Tech Stack

| Concern | Technology |
|---|---|
| Language | Java 17 |
| Build | Maven (multi-module, wrapper included) |
| Framework | Spring Boot 3.3.4 |
| Reactive | Project Reactor (Mono / Flux) |
| Messaging | Kafka + RabbitMQ (Spring Cloud Stream) |
| Serialisation | Apache Avro 1.11.3 + Confluent Schema Registry 7.6.0 |
| API Docs | Springdoc OpenAPI 2.6.0 (WebFlux) |
| Mapping | MapStruct 1.5.5 |
| Boilerplate | Lombok 1.18.32 |
| Unit tests | JUnit 5, Mockito, AssertJ |
| BDD tests | Cucumber 7.18.0 |
| Integration | TestContainers 1.20.3 (PostgreSQL, Kafka) |
| Module system | Java Platform Module System (JPMS) |

---

## Domain Model

### Aggregate Root — `PricingPolicy`

The central concept. Represents a pricing rule applied to a voting event edition.

| Lifecycle state | Meaning |
|---|---|
| `ACTIVE` | Policy is in use |
| `DEACTIVATED` | Temporarily suspended |
| `DELETED` | Soft-deleted, recoverable |

**Core operations:**
- Vote price management: `updateVotePriceAmount`, `updateVotePriceMinimumQuantity`, `updateVotePriceStepQuantity`, `setVotePriceCap`, `removeVotePriceCap`
- Coupon management: `applyCoupon`, `removeCoupon`
- Lifecycle: `deactivate`, `reactivate`, `softDelete`, `recoverDeletedPolicy`

### Value Objects

| Object | Responsibility |
|---|---|
| `Money` | Currency-typed monetary amount, validated against `DomainCurrency` |
| `VotePrice` | Immutable vote pricing config: amount, minQty, stepQty, optional cap |
| `DomainCurrency` | Enum of allowed currencies enforced at boundaries |
| `CouponPromoType` | Enum: `PERCENTAGE`, `FIXED_AMOUNT`, etc. |
| `PricingPolicyId`, `CouponId`, `EditionId`, `EventId` | Typed identity wrappers |

### Domain Events (13)

Published by the aggregate whenever state changes — consumed by downstream services via Kafka/RabbitMQ.

| Category | Events |
|---|---|
| Price rules | `PriceRuleCreatedEvent`, `PriceRuleUpdatedEvent`, `PriceRuleActivatedEvent`, `PriceRuleDeactivatedEvent`, `PriceRuleDeletedEvent` |
| Vote price | `VotePriceUpdatedEvent` (with change type: PRICE_AMOUNT, MIN_QUANTITY, STEP_QUANTITY, CAP_SET, FULL_CONFIGURATION), `VotePriceCapRemovedEvent` |
| Promotions | `PromoCreatedEvent`, `PromoUpdatedEvent`, `PromoAppliedToPriceEvent`, `PromoRedeemEvent`, `PromoExpiredEvent` |
| Currency | `CurrencyRateUpdatedEvent` |

---

## Use Cases

| Use Case | Description |
|---|---|
| UC1 — Create price rule | Create a pricing policy for an edition/event with optional coupon |
| UC2 — Update vote price | Granular updates to amount, min quantity, step quantity |
| UC3 — Manage price cap | Set or remove a maximum purchase cap |
| UC4 — Policy lifecycle | Activate, deactivate, soft-delete, recover |
| UC5 — Apply promotions | Apply, remove, activate, deactivate, redeem coupons |
| UC6 — Batch operations | Bulk apply/remove coupons across multiple policies |
| UC7 — Currency exchange | Fetch and refresh forex rates, convert Money between currencies |

---

## Building & Running

> Prerequisites: JDK 17, Maven (or use the included wrapper)

```bash
# Build all modules and run all tests
./mvnw package

# Run unit tests only
./mvnw test

# Run integration tests (TestContainers — requires Docker)
./mvnw verify
```

Windows:
```cmd
mvnw.cmd package
```

---

## Testing Strategy

- **Do not mock domain objects** — use real aggregates, entities, and value objects in tests; mock only the repository and infrastructure layer
- **Unit tests** cover: `PricingPolicy` aggregate, `Coupons` entity, all value objects, all specifications, and domain service implementations
- **BDD (Cucumber)** feature files describe the system's behaviour from the outside:

| Feature file | Covers |
|---|---|
| `price_rule_create_management.feature` | UC1 — policy creation, validation, edge cases |
| `price_rule_update_management.feature` | UC2–UC4, UC6 — price updates, lifecycle, cap management |
| `promotion-application.feature` | UC5 — coupon application and promotion scenarios |
| `currency-exchange.feature` | UC7 — exchange rate updates and currency conversion |
| `promotion-analytics.feature` | Promotion analytics (in progress) |

---

## Project Status

| Layer | Status |
|---|---|
| Domain | Complete — aggregates, value objects, events, specifications, services |
| Application | Complete — reactive ports, use cases, batch operations |
| Infrastructure | In progress — adapter implementations pending |
