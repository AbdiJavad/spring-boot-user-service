# Architecture Documentation (arc42) - Spring Boot User Service

**System:** `spring-boot-user-service`
**Version:** 1.0.0
**Authors:** Javad Abdi
**Standards Compliance:** arc42 Template, Clean Architecture, GDPR Art. 32 / BaFin BAIT aligned

---

## 1. Introduction and Goals

The `spring-boot-user-service` is an enterprise-grade Identity & User Management microservice engineered on Java 21 LTS and Spring Boot 3.3.3. It provides high-performance stateless authentication, proactive token revocation, robust auditability, and production-grade observability suitable for regulated European FinTech environments.

### 1.1 Quality Goals
| Priority | Quality Goal | Scenario / Target |
|:---:|:---|:---|
| **1** | **Security & Compliance** | Strict token rotation (RTR), SHA-256 token blacklisting in Redis, zero secret leak in logs (GDPR-compliant masking). |
| **2** | **Resilience & Availability** | Fail-open token blacklist architecture to prevent single-point-of-failure (SPOF) lockouts if cache degrades. |
| **3** | **Observability** | Full Three Pillars of Observability (Metrics, Logs, Traces) via Prometheus, Micrometer, and OpenTelemetry to Jaeger. |
| **4** | **Maintainability** | Clean separation of concerns, Flyway schema migration validation (`validate`), and strict Testcontainers coverage. |

### 1.2 Stakeholders
- **Security & Compliance Officers:** Require GDPR auditability, token blacklisting, and principle of least privilege.
- **SRE & Operations Engineers:** Require standardized Prometheus scrape targets, structured metrics, and low-noise alerts.
- **API Clients / Frontend Developers:** Require OpenAPI documentation and predictable RESTful status codes.

---

## 2. Architecture Constraints
- **Runtime:** OpenJDK 21 LTS (64-Bit Server VM).
- **Framework:** Spring Boot 3.3.3, Spring Security 6.
- **Database:** PostgreSQL 16 (with Flyway database migrations `V1`..`V5`).
- **Caching & Ephemeral Store:** Redis 7 (TTL-backed token blacklist storage).
- **Containerization:** Multi-stage, non-root user Docker container (`eclipse-temurin:21-jre-alpine`).

---

## 3. System Scope and Context

### 3.1 Business & Technical Context (C4 Context Diagram)
```mermaid
flowchart TD
Client["Client / API Consumer
(Web, Mobile, External Services)"]
Service["spring-boot-user-service
(Spring Boot 3.3.3 / Java 21)"]
DB[("PostgreSQL 16
(Persistent Store)")]
Cache[("Redis 7
(Token Blacklist)")]
Prom["Prometheus
(Metrics Collector)"]
Grafana["Grafana
(Telemetry Dashboard)"]
Jaeger["Jaeger
(Distributed Tracing)"]

Client -->|HTTPS / REST / JWT| Service
Service -->|JDBC / Flyway| DB
Service -->|Jedis / Redis Protocol| Cache
Prom -->|Scrape /actuator/prometheus| Service
Grafana -->|PromQL Queries| Prom
Service -->|OTLP Traces| Jaeger
```

---

## 4. Solution Strategy
1. **Stateless JWT with Proactive Revocation:** Stateless authentication for horizontal scalability paired with a Redis blacklist for instantaneous token invalidation on logout.
2. **Fail-Open Resilience Pattern:** Cache failures log structured warnings and increment Micrometer counters (`security.token.blacklist.operations`) while allowing authentication requests to proceed gracefully.
3. **Automated Schema Evolution:** Flyway tracks and applies database migrations from `V1` to `V5`, with JPA `hibernate.ddl-auto=validate` enforcing schema integrity.
4. **GDPR Data Minimization & Security:** Passwords hashed with BCrypt, tokens identified via cryptographic SHA-256 digests in logs to eliminate PII leakage.

---

## 5. Building Block View

### 5.1 Level 1: System Decomposition
- **Presentation Layer:** `AuthController`, `UserController`, `GlobalExceptionHandler` exposing REST APIs.
- **Security Layer:** `JwtAuthenticationFilter`, `SecurityConfig`, `CustomAuthenticationEntryPoint`, `CustomAccessDeniedHandler`.
- **Domain & Service Layer:** `UserService`, `JwtService`, `TokenBlacklistService`, `RefreshTokenService`.
- **Persistence Layer:** Spring Data JPA repositories (`UserRepository`, `RefreshTokenRepository`) mapped to PostgreSQL.

---

## 6. Runtime View

### 6.1 Authentication & Token Issuance Flow
1. Client sends `POST /api/v1/auth/login` with credentials.
2. `AuthenticationManager` validates credentials against `UserService`.
3. `JwtService` generates access token (short-lived) and rotating refresh token (persisted in PostgreSQL).
4. Response returns tokens with user claims and assigned roles.

### 6.2 Token Blacklist & Request Interception
1. Client attaches `Bearer <token>` on secured endpoint.
2. `JwtAuthenticationFilter` extracts token and computes SHA-256 fingerprint.
3. `TokenBlacklistService` verifies blacklist state in Redis.
4. If blacklisted: Request rejected immediately with 401 Unauthorized.
5. If Redis unreachable: Service records fail-open metric and allows fallback validation.

---

## 7. Deployment View
The system executes in a containerized environment managed via Docker Compose:
- **Application:** `spring-boot-user-service-app-1` (exposed on `127.0.0.1:9090`)
- **Database:** `spring-boot-user-service-postgres-1` (PostgreSQL 16)
- **Cache:** `spring-boot-user-service-redis-1` (Redis 7 Alpine)
- **Observability:** Prometheus (`9091:9090`), Grafana (`3000:3000`), Jaeger (`16686:16686`, OTLP `4317/4318`)

---

## 8. Cross-Cutting Concepts
- **Observability Stack:** Custom Micrometer metrics (`security.token.blacklist.*`), Grafana dashboards provisioned via YAML/JSON.
- **Error Handling:** Standardized RFC 7807 problem responses with error codes, timestamps, and request path.
- **Testing Architecture:** Multi-tier testing suite with unit tests and Testcontainers integration tests running on real PostgreSQL and Redis instances.

---

## 9. Architecture Decisions (ADRs)
- **ADR-01: Redis Blacklist with Fail-Open Semantics:** Prioritize availability over strict locking during transient cache outages while alerting via Prometheus.
- **ADR-02: Flyway over Hibernate DDL Auto:** Guarantee zero untracked production schema alterations.
- **ADR-03: OpenTelemetry Distributed Tracing:** Standardize tracing telemetry across microservice boundaries.
