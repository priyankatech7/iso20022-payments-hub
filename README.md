# ISO 20022 Payments Hub

![CI](https://github.com/priyankatech7/iso20022-payments-hub/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-21-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-3.8-black)

A cross-border payments microservice built the way banks need them to work: payments are accepted
exactly once, never lost between the database and the message bus, sent on as **ISO 20022 pacs.008**
messages, and tracked through a strict lifecycle with a full audit trail.

> Built as a portfolio project from my experience delivering SWIFT cross-border payments and core
> banking integrations at ANZ and Wells Fargo. All code and data here are original and synthetic.

## What it shows

| Concern | How it is handled |
|---|---|
| **No duplicate payments** | Mandatory `Idempotency-Key` header with a unique constraint; retries return the original payment, and concurrent duplicates are resolved safely |
| **No lost or phantom events** | Transactional outbox: the payment and its event commit in one database transaction, then a poller publishes to Kafka |
| **Scales horizontally** | Outbox rows are claimed with `FOR UPDATE SKIP LOCKED`, so several instances can publish without double-sending |
| **ISO 20022** | Builds a `pacs.008.001.08` FI-to-FI customer credit transfer with UETR (SWIFT gpi tracking), IBANs, BICs and settlement details |
| **Correct lifecycle** | Explicit state machine (`RECEIVED → VALIDATED → SENT_TO_GATEWAY → SETTLED / REJECTED`); illegal moves fail fast |
| **Resilient consumers** | Idempotent Kafka listeners, exponential-backoff retries and a dead-letter topic per stream |
| **Validation** | IBAN mod-97 check with Gulf country lengths (AE, SA, QA, BH, KW, OM), ISO 9362 BIC and ISO 4217 currency |
| **Security** | OAuth 2.0 resource server; `payments:write` / `payments:read` scopes issued by Keycloak |
| **Reject reasons** | ISO 20022 reason codes (`AM02` amount limit, `RR04` simulated sanctions screening hit) |
| **Audit** | Append-only status history for every payment |
| **Modern Java** | Java 21 with virtual threads enabled, records, switch expressions |
| **Quality** | Unit tests plus end-to-end Testcontainers tests on real PostgreSQL and Kafka, JaCoCo coverage, GitHub Actions CI |

## Architecture

```mermaid
flowchart LR
    C[Client / channel app] -- "POST /api/v1/payments<br/>JWT + Idempotency-Key" --> API[Payments API]
    API -- "one transaction" --> DB[(PostgreSQL<br/>payment · history · outbox)]
    P[Outbox publisher] -- "SKIP LOCKED poll" --> DB
    P -- "payments.outbound" --> K{{Kafka}}
    K --> G[SWIFT gateway simulator<br/>builds pacs.008]
    G -- "payments.status<br/>(ACSC / RJCT)" --> K
    K --> L[Status listener]
    L -- "SETTLED / REJECTED<br/>+ audit row" --> DB
    K -. "after retries" .-> DLT[(*.DLT topics)]
```

## Payment lifecycle

```mermaid
stateDiagram-v2
    [*] --> RECEIVED
    RECEIVED --> VALIDATED
    RECEIVED --> REJECTED
    VALIDATED --> SENT_TO_GATEWAY: outbox published
    VALIDATED --> REJECTED
    SENT_TO_GATEWAY --> SETTLED: pacs.002 ACSC
    SENT_TO_GATEWAY --> REJECTED: pacs.002 RJCT
    SETTLED --> [*]
    REJECTED --> [*]
```

## Run it locally

Prerequisites: Java 21, Maven 3.9+, Docker.

```bash
docker compose up -d          # PostgreSQL, Kafka (KRaft) and Keycloak
mvn spring-boot:run           # API on http://localhost:8080
```

Then open [`requests.http`](requests.http) in IntelliJ or VS Code (REST Client) and run the requests in order:

1. Get a token from Keycloak (client credentials).
2. Submit a payment: it moves to `SETTLED` within a second.
3. Re-send with the same `Idempotency-Key`: you get the same payment back, not a duplicate.
4. Fetch the payment to see its status history.
5. Send to a creditor named "Blocked Imports Ltd": it is rejected with `RR04`.

The generated pacs.008 XML is printed in the application log.

### Example request

```http
POST /api/v1/payments
Authorization: Bearer <token>
Idempotency-Key: inv-2026-001
Content-Type: application/json

{
  "debtor":   { "name": "Al Noor Trading LLC", "iban": "AE070331234567890123456", "bic": "EBILAEAD" },
  "creditor": { "name": "Northwind Components Ltd", "iban": "GB29NWBK60161331926819", "bic": "NWBKGB2L" },
  "amount": 25000.00,
  "currency": "AED",
  "remittanceInfo": "Invoice 2026-001"
}
```

Responses: `201 Created` for a new payment, `200 OK` for a repeated key, `400` for invalid input
(problem+json with field errors), `422` for business-rule violations, `401` / `403` for missing token or scope.

## Tests

```bash
mvn verify     # unit + Testcontainers integration tests, coverage report in target/site/jacoco
```

The integration test drives the full flow through real PostgreSQL and Kafka containers: settlement,
idempotent retries, screening rejection, IBAN validation and scope checks.

## Project layout

```
src/main/java/com/priyankatech/payments
├── api          REST controller, request/response records, problem+json errors
├── service      PaymentService (idempotent create), PaymentLifecycle (state changes + audit)
├── domain       Payment, PaymentStatus state machine, status history, outbox event
├── outbox       OutboxPublisher (SKIP LOCKED polling)
├── gateway      Pacs008Builder and the SWIFT gateway simulator
├── messaging    Kafka event records and the status listener
├── validation   IBAN / BIC / currency validators
└── config       Kafka topics and error handling, security, app properties
```

## Production notes

Things I would add before running this in a bank:

- Real sanctions and fraud screening, and pacs.008 validation against the official XSD / CBPR+ usage guidelines
- Outbox clean-up job and table partitioning by date
- Schema registry (Avro or Protobuf) for Kafka events
- Distributed tracing (OpenTelemetry) carrying the UETR as a correlation id
- Kubernetes manifests with health probes and a Kafka consumer-lag based autoscaler

## License

MIT
