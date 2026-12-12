# Bank System

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.6-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-Versioned%20DDL-CC0200?logo=flyway&logoColor=white)
![Docker](https://img.shields.io/badge/Container-Distroless%20Non--Root-2496ED?logo=docker&logoColor=white)

A double-entry core banking backend built as two isolated Spring Boot microservices (`identity-service` and `banking-service`) backed by dedicated PostgreSQL 17 databases.

The system is engineered around strict financial correctness under concurrency: deterministic lock ordering to prevent deadlocks, database-enforced accounting invariants, race-proof idempotency with payload fingerprinting, connection-pool isolation for cross-service HTTP calls, and automated Testcontainers verification against real PostgreSQL instances.

---

## Table of Contents

- [System Architecture](#system-architecture)
- [Transfer Execution Flow](#transfer-execution-flow)
- [Data Model & Financial Invariants](#data-model--financial-invariants)
- [Engineering Design Decisions](#engineering-design-decisions)
- [API Reference & Error Contract](#api-reference--error-contract)
- [Configuration](#configuration)
- [Running Locally](#running-locally)
- [Verification & Invariant Test Suite](#verification--invariant-test-suite)
- [Repository Layout](#repository-layout)
- [Roadmap](#roadmap)

---

## System Architecture

```mermaid
flowchart LR
    Client([API Client])

    subgraph Identity["identity-service (:8081)"]
        UC[UserController] --> US[UserService<br/>BCrypt + Validation]
        US --> IDB[(identity_db<br/>PostgreSQL 17)]
    end

    subgraph Banking["banking-service (:8082)"]
        WC[WalletController] --> WS[WalletService]
        WC --> BS[BalanceService]
        TC[TransferController] --> TS[TransferService]
        HC[TransactionHistoryController] --> HS[TransactionHistoryService]

        WS -->|Sync HTTP check<br/>outside DB tx| IC[IdentityClient<br/>1s conn / 2s read timeout]
        WS --> BDB[(banking_db<br/>PostgreSQL 17)]
        BS --> BDB
        TS --> BDB
        HS --> BDB
    end

    Client --> UC
    Client --> WC
    Client --> TC
    Client --> HC
    IC -->|GET /users/id/exists| UC
```

### Service Boundaries

| Service | Port | Database | Ownership |
| :--- | :--- | :--- | :--- |
| `identity-service` | `8081` | `identity_db` | User lifecycle, unique email enforcement, BCrypt credential hashing, existence checks |
| `banking-service` | `8082` | `banking_db` | Wallet provisioning, double-entry ledger, materialized balance projections, idempotent transfers, cursor-paginated history |

---

## Transfer Execution Flow

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant TS as TransferService
    participant DB as PostgreSQL (banking_db)

    C->>TS: POST /wallets/transfer<br/>Header: Idempotency-Key
    TS->>TS: Validate DTO + normalize scale (2)<br/>Compute SHA-256 request_hash
    TS->>DB: SELECT * FROM transactions<br/>WHERE idempotency_key = ?
    alt Existing key found
        TS->>TS: Compare stored request_hash
        TS-->>C: 200 OK (stored response) OR 409 Conflict
    else New key
        TS->>DB: BEGIN TRANSACTION
        TS->>DB: SELECT ... FROM wallet_balances<br/>WHERE wallet_id = min(from, to) FOR UPDATE
        TS->>DB: SELECT ... FROM wallet_balances<br/>WHERE wallet_id = max(from, to) FOR UPDATE
        TS->>TS: Verify sender.balance >= amount
        TS->>DB: INSERT INTO transactions (saveAndFlush)
        Note over TS,DB: Concurrent duplicate key fails here,<br/>rolls back, and re-reads winner in fresh tx
        TS->>DB: INSERT 2 rows INTO ledger_entries (DEBIT, CREDIT)
        TS->>DB: UPDATE wallet_balances (sender -, receiver +)
        TS->>DB: COMMIT
        TS-->>C: 200 OK (TransferResponse)
    end
```

---

## Data Model & Financial Invariants

### Core Accounting Invariants

1. **Zero-Sum Conservation:** Every `TRANSFER` transaction writes exactly two `ledger_entries` rows (`DEBIT` on source wallet, `CREDIT` on destination wallet) of equal positive `NUMERIC(19,2)` amount.
2. **Ledger-to-Projection Parity:** For every wallet `w` at any committed point in time:
   ```text
   SUM(amount WHERE entry_type = 'CREDIT') - SUM(amount WHERE entry_type = 'DEBIT') == wallet_balances.balance
   ```
3. **Non-Negativity & Precision:** Enforced both at the application boundary (`@Positive`, `@Digits(integer = 17, fraction = 2)`, `RoundingMode.UNNECESSARY`) and in PostgreSQL (`chk_positive_amount`, `chk_non_negative_balance`, `chk_transaction_positive_amount`).
4. **Schema Governance:** Both services run with `spring.jpa.hibernate.ddl-auto=validate`; all DDL is strictly versioned through Flyway migrations.

### Schema & Migration History

**`identity_db`**
| Migration | Scope |
| :--- | :--- |
| `V1__create_users.sql` | `users` table (`BIGSERIAL` PK, unique `email`, `password_hash`, `created_at`) |
| `V2__seed_users.sql` | Local seed users (`id=1` Alice, `id=2` Bob) + `users_id_seq` resync |

**`banking_db`**
| Migration | Scope |
| :--- | :--- |
| `V1__create_wallets.sql` | `wallets` table (`BIGSERIAL` PK, unique `user_id`) |
| `V2__create_transactions.sql` | `transactions` table (`UUID` PK, `transaction_type`, `status`, unique `idempotency_key`) |
| `V3__create_ledger_entries.sql` | Append-only `ledger_entries` (`transaction_id` FK, `wallet_id` FK, `entry_type`, `NUMERIC(19,2)`) |
| `V4__create_wallet_balances.sql` | Materialized read projection (`wallet_id` PK/FK, `balance NUMERIC(19,2)`) |
| `V5__create_indexes.sql` | Composite keyset index `(wallet_id, id DESC)` on `ledger_entries` + lookup indexes |
| `V6__add_check_constraints.sql` | Enum domain `CHECK` constraints (`entry_type`, `status`, `transaction_type`) |
| `V7__amount_constraints.sql` | `ledger_entries.amount > 0` and `wallet_balances.balance >= 0` |
| `V8__seed_test_data.sql` | Local seed wallets (`id=1` with `10000.00`, `id=2` with `5000.00`) |
| `V9__hardening_and_idempotency_metadata.sql` | Resyncs `wallets_id_seq`, drops unused `idx_wallet_balances_balance`, adds `DEPOSIT` type + `amount`/`request_hash` columns, and reconciles seeded balances with `CREDIT` ledger entries |

---

## Engineering Design Decisions

### 1. Deterministic Pessimistic Lock Ordering vs. Optimistic Locking
Contended transfers between the same pair of accounts (`A -> B` and `B -> A`) cause high retry amplification under optimistic locking (`@Version`) and deadlocks under unordered row locks. `TransferService` locks `wallet_balances` rows via `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) in strict ascending `wallet_id` order (`min(from, to)` then `max(from, to)`). This establishes a global lock acquisition order, making circular wait impossible.

### 2. Race-Proof Idempotency with Request Fingerprinting
A naive `findByIdempotencyKey()` check before inserting is vulnerable to concurrent duplicate retries passing the check simultaneously. `TransferService` handles this in two layers:
* **Atomic collision handling:** `transactionRepository.saveAndFlush(tx)` forces PostgreSQL's unique constraint on `idempotency_key` inside a `TransactionTemplate` block. If a concurrent retry loses the race, the transaction rolls back cleanly and `TransferService` re-reads the winning row in a fresh transaction (avoiding PostgreSQL `25P02` aborted-transaction state).
* **Payload integrity:** Every transaction stores `request_hash = SHA-256(fromWalletId:toWalletId:amount)` and `amount`. Replaying a key with the same payload returns the stored original `TransferResponse`; reusing a key with different parameters returns `409 Conflict` instead of silently echoing mismatched data.

### 3. Isolating Cross-Service HTTP I/O from Database Transactions
`WalletService.createWallet()` executes `identityClient.userExists(userId)` *outside* `TransactionTemplate`. Opening a `@Transactional` boundary before an external HTTP call pins a HikariCP connection for the entire network round-trip, which can exhaust the connection pool during upstream latency spikes. `RestClient` is further bounded with explicit connect (`1000ms`) and read (`2000ms`) timeouts, mapping any `RestClientException` to `503 Service Unavailable`.

### 4. PostgreSQL HOT Updates & Keyset Pagination
* **HOT update preservation:** `V9` drops the unused index on `wallet_balances(balance)`. Because `balance` is mutated on every transfer, indexing it prevents PostgreSQL Heap-Only Tuple (HOT) updates on the highest-churn table, causing unnecessary write amplification and index bloat.
* **O(1) cursor pagination:** `TransactionHistoryService` queries `Top21` rows (`id < cursor ORDER BY id DESC`) against `idx_ledger_wallet_id_id (wallet_id, id DESC)`, returning `PAGE_SIZE = 20` items plus `nextCursor` and `hasMore` without `OFFSET` scans or `COUNT(*)` queries.
* **Read-only transactions:** Query services (`BalanceService`, `TransactionHistoryService`, `UserService` reads) are annotated `@Transactional(readOnly = true)` to skip Hibernate dirty-checking overhead.

### 5. Minimal-CVE Container Packaging
Both services use multi-stage Dockerfiles built on `cgr.dev/chainguard/maven:latest` and run on `gcr.io/distroless/java21-debian12:nonroot` (no shell, no package manager, non-root user by default), with explicit JVM heap ceilings (`-XX:MaxRAMPercentage=75.0`) and container memory limits in `docker-compose.yml`.

---

## API Reference & Error Contract

All error responses conform to **RFC 7807 `ProblemDetail`** (`application/problem+json`). Raw JPA entities are never exposed directly in controller responses.

### `identity-service` (`http://localhost:8081`)

| Method | Endpoint | Request / Params | Success | Error Codes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/users` | JSON `{ name, email, password (8-128 chars) }` | `201 Created` (`UserResponse`) | `400`, `409` |
| `GET` | `/users/{id}` | Path `id` | `200 OK` (`UserResponse`) | `404` |
| `GET` | `/users/email/{email}` | Path `email` | `200 OK` (`UserResponse`) | `404` |
| `GET` | `/users/{id}/exists` | Path `id` | `200 OK` (`boolean`) | — |

### `banking-service` (`http://localhost:8082`)

| Method | Endpoint | Request / Params | Success | Error Codes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/wallets/{userId}` | Path `userId` | `201 Created` (`WalletResponse`) | `404`, `409`, `503` |
| `GET` | `/wallets/{walletId}` | Path `walletId` | `200 OK` (`BalanceResponse`) | `404` |
| `POST` | `/wallets/transfer` | Header `Idempotency-Key` (non-blank); JSON `{ fromWalletId, toWalletId, amount }` | `200 OK` (`TransferResponse`) | `400`, `404`, `409`, `422` |
| `GET` | `/transactions` | Query `walletId` (required), `cursor` (optional) | `200 OK` (`TransactionHistoryResponse`) | `404` |

### Error Status Mapping

| HTTP Status | Trigger |
| :--- | :--- |
| `400 Bad Request` | Bean validation failure (`@Valid`), missing/blank `Idempotency-Key`, self-transfer (`fromWalletId == toWalletId`) |
| `404 Not Found` | Unknown `userId`, unknown `email`, or unknown `walletId` |
| `409 Conflict` | Duplicate user email, duplicate wallet for `userId`, or `Idempotency-Key` reused with a different transfer payload |
| `422 Unprocessable Entity` | Insufficient sender balance |
| `503 Service Unavailable` | `identity-service` unreachable, timed out, or returned a transport/upstream error |

### End-to-End Walkthrough

```bash
# 1. Register a user (password hashed with BCrypt)
curl -s -X POST http://localhost:8081/users \
  -H "Content-Type: application/json" \
  -d '{"name":"Charlie","email":"charlie@test.com","password":"strongpassword123"}'

# 2. Provision a wallet for user 3 (verifies user via identity-service)
curl -s -X POST http://localhost:8082/wallets/3

# 3. Execute an idempotent transfer from seeded wallet 1 (10000.00) to wallet 2 (5000.00)
curl -s -X POST http://localhost:8082/wallets/transfer \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: tx-2026-0001" \
  -d '{"fromWalletId":1,"toWalletId":2,"amount":250.00}'

# 4. Safe retry with identical key and payload -> returns original transactionId (no double debit)
curl -s -X POST http://localhost:8082/wallets/transfer \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: tx-2026-0001" \
  -d '{"fromWalletId":1,"toWalletId":2,"amount":250.00}'

# 5. Reusing the key with a different amount -> 409 Conflict (RFC 7807 ProblemDetail)
curl -s -X POST http://localhost:8082/wallets/transfer \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: tx-2026-0001" \
  -d '{"fromWalletId":1,"toWalletId":2,"amount":999.00}'

# 6. Inspect balance and cursor-paginated ledger entries
curl -s http://localhost:8082/wallets/1
curl -s "http://localhost:8082/transactions?walletId=1"
```

---

## Configuration

| Variable | Service | Default | Description |
| :--- | :--- | :--- | :--- |
| `SERVER_PORT` | Both | `8081` / `8082` | HTTP listener port |
| `DB_URL` | Both | `jdbc:postgresql://localhost:5432/{identity_db\|banking_db}` | PostgreSQL JDBC URL |
| `DB_USERNAME` | Both | `postgres` | Database user |
| `DB_PASSWORD` | Both | `postgres` | Database password |
| `IDENTITY_SERVICE_URL` | `banking-service` | `http://localhost:8081` | Base URL for `IdentityClient` |

`banking-service` client timeouts are configured via `identity.service.connect-timeout-ms` (`1000`) and `identity.service.read-timeout-ms` (`2000`). Both services expose `/actuator/health` and `/actuator/info`.

---

## Running Locally

### Prerequisites
* Docker Engine / Docker Desktop with Compose v2
* Java 21 (only required to run Maven tests outside Docker)

### Start Full Stack

```bash
docker compose build identity-service
docker compose build banking-service
docker compose up
```

PostgreSQL automatically initializes both `identity_db` and `banking_db` via `docker/postgres/init-dbs.sql`, and Flyway applies all migrations on service boot.

---

## Verification & Invariant Test Suite

Tests run against ephemeral **PostgreSQL 17** containers via Testcontainers (`@ServiceConnection`)—no local database installation is required. GitHub Actions CI (`.github/workflows/ci.yml`) runs the full matrix on every push to `main` and every pull request.

```bash
cd identity-service && ./mvnw test
cd ../banking-service && ./mvnw test
```

### Integration Test Matrix

| Test Suite | Test Case | Workload | Verified Invariants |
| :--- | :--- | :--- | :--- |
| `IdentityServiceApplicationTests` | `contextLoads` | Flyway `V1`–`V2` + Hibernate `validate` | Schema parity and Spring context boot |
| `BankingServiceApplicationTests` | `contextLoads` | Flyway `V1`–`V9` + Hibernate `validate` | Schema parity, sequence resync, and seed ledger reconciliation |
| `TransferConcurrencyIntegrationTest` | `bidirectionalConcurrentTransfers_noDeadlocksAndExactConservation` | 8 workers, 40 opposing transfers (`20 A->B`, `20 B->A`) | Zero deadlocks, zero errors, exact final balances (`900.00` / `1100.00`), zero ledger drift |
| `TransferConcurrencyIntegrationTest` | `concurrentIdempotencyStorm_executesOnceAndRejectsPayloadMismatch` | 8 simultaneous threads sharing 1 `Idempotency-Key`, followed by mismatched replay | Exactly 1 `Transaction`, 2 `LedgerEntry` rows, single balance debit, `IdempotencyConflictException` (`409`) on payload mismatch |
| `TransferConcurrencyIntegrationTest` | `randomizedConcurrentTransfers_reconcileZeroDriftBetweenLedgerAndProjection` | 8 workers, 48 randomized transfers across 4 wallets with contested insufficient-funds rejections | Total system balance conserved (`1200.00`) and `SUM(CREDIT) - SUM(DEBIT) == wallet_balances.balance` for every wallet |

---

## Repository Layout

```text
bank-system/
├── .github/workflows/ci.yml          # Matrix CI running Testcontainers suites for both services
├── docker/postgres/init-dbs.sql      # Provisions identity_db and banking_db
├── docker-compose.yml                # Memory-capped local stack (Postgres 17 + both services)
├── identity-service/
│   ├── Dockerfile                    # Chainguard Maven build -> Distroless Java 21 runtime
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/bank/identityservice/
│       │   ├── config/               # PasswordConfig (BCrypt)
│       │   ├── controller/           # UserController
│       │   ├── dto/                  # Validated CreateUserRequest, UserResponse
│       │   ├── exception/            # Domain exceptions + RFC 7807 GlobalExceptionHandler
│       │   ├── model/                # User entity
│       │   ├── repository/           # UserRepository
│       │   └── service/              # UserService
│       └── main/resources/db/migration/
└── banking-service/
    ├── Dockerfile                    # Chainguard Maven build -> Distroless Java 21 runtime
    ├── pom.xml
    └── src/
        ├── main/java/com/bank/bankingservice/
        │   ├── client/               # IdentityClient
        │   ├── config/               # RestClientConfig (connect/read timeouts)
        │   ├── controller/           # WalletController, TransferController, TransactionHistoryController
        │   ├── dto/                  # TransferRequest/Response, WalletResponse, BalanceResponse, LedgerEntryResponse, TransactionHistoryResponse
        │   ├── exception/            # Domain exceptions + RFC 7807 GlobalExceptionHandler
        │   ├── model/                # Wallet, WalletBalance, Transaction, LedgerEntry + enums
        │   ├── repository/           # JPA repositories + PESSIMISTIC_WRITE & keyset queries
        │   └── service/              # TransferService, WalletService, BalanceService, TransactionHistoryService
        ├── main/resources/db/migration/
        └── test/java/com/bank/bankingservice/
            ├── AbstractPostgresIntegrationTest.java
            ├── BankingServiceApplicationTests.java
            └── TransferConcurrencyIntegrationTest.java
```

---

## Roadmap

* **v1.1 — Asymmetric Auth & Ownership Boundary:** RS256/EdDSA JWT issuance + `/.well-known/jwks.json` in `identity-service`, local JWKS verification in `banking-service`, and `sub`-claim wallet ownership enforcement.
* **v1.2 — Distributed Event Consistency:** Transactional Outbox table (`SELECT ... FOR UPDATE SKIP LOCKED`) publishing `TransferCompleted` events to Kafka/Redpanda with an idempotent downstream consumer (`processed_events`).
* **v1.3 — Observability & Contention Benchmarks:** OpenTelemetry distributed tracing, Prometheus lock-wait / outbox-lag metrics, scheduled ledger reconciliation job, and `k6` uniform vs. Zipfian hot-account load benchmarks.
````[cite: 2]