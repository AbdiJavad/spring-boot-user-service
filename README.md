# Spring Boot User Service & Observability Platform

[![Java 21](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.3-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue.svg)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-7-red.svg)](https://redis.io/)
[![Prometheus](https://img.shields.io/badge/Prometheus-v3.1.0-e6522c.svg)](https://prometheus.io/)
[![Grafana](https://img.shields.io/badge/Grafana-11.4.0-f46800.svg)](https://grafana.com/)
[![Jaeger](https://img.shields.io/badge/Jaeger-1.60-lightgrey.svg)](https://www.jaegertracing.io/)
[![arc42](https://img.shields.io/badge/Architecture-arc42-yellow.svg)](docs/arc42/architecture.md)

Production-ready Identity and Access Management (IAM) microservice engineered with **Java 21**, **Spring Boot 3.3.3**, and **Spring Security 6**. Designed for high-throughput, low-latency enterprise environments complying with European FinTech (BaFin BAIT) and GDPR principles.

---

## 🏛️ Architecture Documentation (arc42)

Full engineering specification, architectural decisions (ADRs), runtime sequences, and security matrices are documented following the **arc42** standard:

👉 **[Read the Full arc42 Architecture Specification](docs/arc42/architecture.md)**

---

## 🚀 Key Highlights & Capabilities

* **Stateless Authentication with Stateful Invalidation:**
  * JWT access tokens + cryptographically secure Refresh Token rotation (persisted in PostgreSQL).
  * High-performance token blacklisting using Redis with a resilient **Fail-Open** circuit pattern.
* **Database & Migration Integrity:**
  * PostgreSQL 16 schema versioned and validated via **Flyway migrations** (`V1` through `V5`).
  * `spring.jpa.hibernate.ddl-auto=validate` enforced for zero unverified schema mutations.
* **Three Pillars of Observability:**
  * **Metrics:** Micrometer integration with low-cardinality counters and timer telemetry.
  * **Monitoring:** Pre-configured Prometheus scrape engine and Grafana dashboards for Golden Signals and Token Blacklist operations.
  * **Distributed Tracing:** OpenTelemetry exporter sending live traces to Jaeger.
* **GDPR & Enterprise Hardening:**
  * Strict password hashing (BCrypt).
  * GDPR-compliant SHA-256 token hashing for logging and blacklist lookups (zero secret leakage).
  * Test-driven development with 50+ unit and **Testcontainers** integration tests.

---

## 🧩 System Architecture

```mermaid
flowchart TD
    Client["Client / External Consumers"]

    subgraph Core [User Service Application]
        Filter["JwtAuthenticationFilter"]
        AuthCtrl["AuthController / UserController"]
        TokenSvc["TokenBlacklistService"]
        UserSvc["UserService & JwtService"]
    end

    subgraph Data [Data Tier]
        PG[("PostgreSQL 16
Flyway Managed")]
        Redis[("Redis 7
Token Blacklist")]
    end

    subgraph Telemetry [Observability Tier]
        Prom["Prometheus (9091)"]
        Grafana["Grafana (3000)"]
        Jaeger["Jaeger (16686 / OTel)"]
    end

    Client -->|HTTP / REST + JWT| Filter
    Filter -->|Validate Blacklist| TokenSvc
    TokenSvc -->|Jedis / Key Check| Redis
    Filter -->|Route Request| AuthCtrl
    AuthCtrl --> UserSvc
    UserSvc -->|JPA Queries| PG

    Core -.->|Metrics Scrape /actuator/prometheus| Prom
    Prom --> Grafana
    Core -.->|OTLP Traces| Jaeger
```

---

## 🛠️ Quickstart with Docker Compose

Spin up the entire stack (PostgreSQL, Redis, Application, Prometheus, Grafana, Jaeger) with one command:

```bash
# Build and launch all services in detached mode
docker compose up -d --build

# Verify healthy status
docker compose ps
```

### Exposed Endpoints & Dashboards

| Service | Host Port | Path / Description | Credentials |
| :--- | :--- | :--- | :--- |
| **User Service** | `9090` | `/actuator/health` (Health Probes) | - |
| **Prometheus** | `9091` | `/targets` (Scrape Targets) | - |
| **Grafana** | `3000` | Pre-provisioned telemetry dashboards | `admin` / `admin` |
| **Jaeger UI** | `16686` | Distributed trace explorer | - |

---

## 🧪 Verification & Testing

The project maintains comprehensive unit and integration test suites utilizing **Testcontainers**:

```bash
# Run unit and integration tests
./mvnw clean test
```

---

## 📄 License
This project is open-source under the MIT License.
