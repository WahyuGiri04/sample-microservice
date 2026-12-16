# PulseTix — High-Concurrency Event Ticketing & Flash Sale Engine

**PulseTix** adalah platform manajemen tiket acara dan sistem pemesanan *flash sale* berbasis arsitektur *event-driven microservices*. Proyek ini dibangun menggunakan Java 25, Spring Boot 4.2, Spring Cloud 2026.0 (Gateway & Consul), PostgreSQL, Redis, Apache Kafka (KRaft & Kafka Streams), dan Elasticsearch 9.

---

## 1. Tech Stack & Struktur Modul

| Modul / Komponen | Port | Tanggung Jawab Utama |
| :--- | :---: | :--- |
| `pulsetix-common` | - | Kontrak `ApiResponse`, konstanta topic Kafka, dan event DTO bersama. |
| `gateway-service` | `8080` | API Gateway (Spring Cloud Gateway), dynamic routing via Consul (`lb://`), dan propagasi `X-Request-Id`. |
| `catalog-service` | `8081` | CRUD event & tier tiket (PostgreSQL + Flyway), Cache-Aside Redis (TTL jitter), sinkronisasi stok Redis, fuzzy search Elasticsearch, Pricing Strategy (Spring IoC), dan Java Stream aggregation. |
| `booking-service` | `8082` | Flash sale engine: rate limiting & atomic stock decrement via Lua Script Redis, event-driven persistence via Kafka (`ticket.reserved`, `ticket.issued`, `ticket.failed`, DLT), serta `SELECT ... FOR UPDATE` dan `ON CONFLICT` di PostgreSQL. |
| `analytics-service` | `8083` | Real-time sales velocity menggunakan Kafka Streams (tumbling window 1 menit -> Redis) dan analitik historis menggunakan Advance Native SQL (CTE + Window Functions). |

---

## 2. Pemetaan Requirement Teknis

| Area Requirement | Implementasi di PulseTix |
| :--- | :--- |
| **Spring IoC** | Constructor injection, `PricingStrategyRegistry` berbasis `Map<String, TicketPricingStrategy>` (`REGULAR` vs `FLASH_SALE`), custom `@Bean` untuk Redis Lua Script, Kafka Topics, dan Kafka Streams Topology. |
| **Java Stream** | `CatalogStreamAggregator` menggunakan `flatMap`, `groupingBy`, `collectingAndThen`, dan `Collectors.teeing` untuk ringkasan katalog, total kuota, serta rentang harga efektif per kategori. |
| **Advance Native SQL** | `SELECT ... FOR UPDATE` (pessimistic lock) dan `INSERT ... ON CONFLICT DO NOTHING` (idempotency) di `booking-service`; CTE + Window Functions (`DENSE_RANK() OVER`, `SUM() OVER`, `LAG() OVER`) di `analytics-service`. |
| **Containerization & Microservices** | Multi-module Maven, shared multi-stage `docker/Dockerfile.service` (non-root user), file Docker Compose terpisah per komponen di `docker/`, serta service discovery & health check via **Consul**. |
| **Kafka & Stream-Based App** | Event-driven reservation pipeline dengan compensating rollback dan Dead Letter Topic (`ticket.reserved.dlt`), serta **Kafka Streams** 1-minute tumbling window aggregation yang diuji dengan `TopologyTestDriver`. |
| **Redis (Caching & Data Grid)** | Cache-Aside dengan TTL jitter (`300-360s`) untuk pencegahan cache stampede, rate limiter berbasis Lua Script, atomic stock decrement (`DECRBY`), dan reservation hold TTL. |
| **Elasticsearch & Non-Relational DB** | Elasticsearch 9 untuk fuzzy `multi_match` search (`title`, `venue`, `description`, `category`) dengan filter kategori dan rentang harga; Redis sebagai in-memory key-value data grid. |

---

## 3. Diagram Arsitektur

```mermaid
flowchart TB
    Client["Client / k6"] --> GW["gateway-service (:8080)"]
    GW -.->|Discovery| Consul[("Consul (:8500)")]

    GW -->|/api/v1/events/**| CS["catalog-service (:8081)"]
    GW -->|/api/v1/bookings/**| BS["booking-service (:8082)"]
    GW -->|/api/v1/analytics/**| AS["analytics-service (:8083)"]

    CS --> PG[("PostgreSQL")]
    CS --> Redis[("Redis")]
    CS --> ES[("Elasticsearch 9")]

    BS --> Redis
    BS --> Kafka{"Apache Kafka"}
    BS --> PG

    Kafka --> AS
    AS --> Redis
    AS --> PG
```

---

## 4. Diagram Flow

### A. Catalog & Search Flow

```mermaid
sequenceDiagram
    actor Client
    participant GW as gateway-service
    participant CS as catalog-service
    participant PG as PostgreSQL
    participant Redis as Redis
    participant ES as Elasticsearch

    Note over Client,ES: 1. Create Event
    Client->>GW: POST /api/v1/events
    GW->>CS: Forward request
    CS->>PG: Save event & ticket tiers
    CS->>Redis: SET stock:event:{id}:tier:{tierId}
    CS->>Redis: SET cache:event:{id} (TTL 300-360s)
    CS->>ES: Index EventDocument
    CS-->>Client: 201 Created

    Note over Client,ES: 2. Get Event Detail (Cache-Aside)
    Client->>GW: GET /api/v1/events/{id}
    GW->>CS: Forward request
    CS->>Redis: GET cache:event:{id}
    alt Cache Hit
        Redis-->>CS: EventResponse JSON
    else Cache Miss
        CS->>PG: SELECT event + tiers (@EntityGraph)
        CS->>Redis: SET cache:event:{id} (TTL + jitter)
    end
    CS-->>Client: 200 OK

    Note over Client,ES: 3. Fuzzy Search
    Client->>GW: GET /api/v1/events/search?q=...
    GW->>CS: Forward request
    CS->>ES: multi_match (fuzziness AUTO) + filter
    ES-->>CS: Matching EventDocuments
    CS-->>Client: 200 OK
```

### B. Flash Sale Booking & Analytics Flow

```mermaid
sequenceDiagram
    actor Client
    participant GW as gateway-service
    participant BS as booking-service
    participant Redis as Redis (Lua)
    participant Kafka as Apache Kafka
    participant PG as PostgreSQL
    participant AS as analytics-service

    Client->>GW: POST /api/v1/bookings (Idempotency-Key)
    GW->>BS: Forward request
    BS->>Redis: Eval rate_limit.lua
    alt Rate Limit Exceeded
        BS-->>Client: 429 Too Many Requests
    else Allowed
        BS->>Redis: Eval reserve_stock.lua (check & DECRBY + hold TTL)
        alt Stock Insufficient
            BS-->>Client: 409 Conflict (tanpa query PostgreSQL)
        else Stock Reserved
            BS->>Kafka: Publish ticket.reserved
            BS-->>Client: 202 Accepted (PENDING)
        end
    end

    Kafka->>BS: Consume ticket.reserved
    BS->>PG: SELECT available_quota FOR UPDATE
    alt Quota Sufficient
        BS->>PG: UPDATE quota & INSERT booking ON CONFLICT DO NOTHING (ISSUED)
        BS->>Redis: DEL hold:booking:{id}
        BS->>Kafka: Publish ticket.issued
    else Quota Insufficient / Error
        BS->>Redis: INCRBY stock (Compensating Rollback)
        BS->>PG: INSERT booking (FAILED)
        BS->>Kafka: Publish ticket.failed & DLT
    end

    Kafka->>AS: Kafka Streams consume ticket.issued (1m Tumbling Window)
    AS->>Redis: SET analytics:live:{eventId}
    AS->>Kafka: Publish analytics.live.sales
```

---

## 5. Prasyarat & Konfigurasi Environment

Pastikan komponen berikut tersedia di mesin lokal:
- **JDK 25** (untuk build/run lokal via `./mvnw`)
- **Docker & Docker Compose**
- **Infra Existing** yang sudah berjalan di Docker:
  - PostgreSQL (`postgres-db`, network `pgnet`, port `5432`)
  - Redis (`redis`, network `redis_default`, port `6379`)
  - Consul (`consul-server`, network `consul-service_default`, port `8500`)
- **k6** (opsional, untuk menjalankan load test)

### Setup `.env` dan Network
1. Salin template environment dan isi kredensial lokal:
   ```bash
   cp .env.example .env
   ```
2. Buat shared Docker network untuk PulseTix (jika belum ada):
   ```bash
   docker network create pulsetix-net
   ```

---

## 6. Cara Menjalankan

### A. Jalankan Infrastruktur Tambahan (Kafka & Elasticsearch)
Setiap komponen memiliki file Docker Compose terpisah di folder `docker/`:
```bash
docker compose -f docker/docker-compose.kafka.yml up -d
docker compose -f docker/docker-compose.elasticsearch.yml up -d
```

### B. Jalankan Seluruh Microservices via Docker Compose
```bash
docker compose -f docker/docker-compose.services.yml up -d --build
```

Untuk mematikan seluruh service aplikasi:
```bash
docker compose -f docker/docker-compose.services.yml down
```

### C. Jalankan Secara Lokal (Tanpa Docker untuk App)
Muat variabel dari `.env` lalu jalankan masing-masing modul:
```bash
set -a && source .env && set +a
./mvnw -pl catalog-service spring-boot:run
./mvnw -pl booking-service spring-boot:run
./mvnw -pl analytics-service spring-boot:run
./mvnw -pl gateway-service spring-boot:run
```

### D. Menjalankan Unit Test & Load Test
- Jalankan seluruh unit test di semua modul:
  ```bash
  ./mvnw -B test
  ```
- Jalankan simulasi flash sale (100 VU / 200 request untuk 50 tiket) dengan k6:
  ```bash
  k6 run loadtest/flash_sale.js
  ```

---

## 7. Ringkasan Endpoint API (via Gateway `:8080`)

Contoh lengkap URL, header, request body, dan response JSON tersedia di [docs/api-samples.md](docs/api-samples.md).

| Method | Endpoint | Deskripsi |
| :--- | :--- | :--- |
| `POST` | `/api/v1/events` | Membuat event baru beserta tier tiket, init stok Redis, dan index Elasticsearch. |
| `GET` | `/api/v1/events` | Menampilkan seluruh event. |
| `GET` | `/api/v1/events/{eventId}` | Mengambil detail event (Cache-Aside Redis). |
| `GET` | `/api/v1/events/summary` | Ringkasan katalog & breakdown per kategori (Java Stream). |
| `GET` | `/api/v1/events/search?q=&category=&minPrice=&maxPrice=` | Pencarian fuzzy event di Elasticsearch. |
| `POST` | `/api/v1/bookings` | Reservasi tiket flash sale (wajib header `Idempotency-Key`, response `202 Accepted`). |
| `GET` | `/api/v1/bookings/{bookingId}` | Cek status pemesanan (`PENDING` / `ISSUED` / `FAILED`). |
| `GET` | `/api/v1/bookings?userId=` | Riwayat pemesanan user. |
| `GET` | `/api/v1/analytics/live/{eventId}` | Metrik penjualan real-time per menit (Kafka Streams -> Redis). |
| `GET` | `/api/v1/analytics/reports/top-events?limit=5` | Ranking event terlaris per kategori (Native SQL CTE + `DENSE_RANK()`). |
| `GET` | `/api/v1/analytics/reports/revenue-trend?days=30` | Tren pendapatan kumulatif & pertumbuhan harian (Native SQL CTE + `SUM() OVER` + `LAG()`). |
