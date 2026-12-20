# Spring Boot 1.5 -> 4.0.11 (JDK 21) Migration Status & Test Results

- **Target Runtime**: Spring Boot `4.0.11`, Spring Cloud `2025.1.6`, JDK `21.0.13.1-tem`, Red Hat `ubi9/openjdk-21-runtime`
- **Microservices Branch**: `migration/boot-4-jdk21`
- **Upgrade Strategy**: 2 microservices per batch with live mixed-fleet coexistence verification (`./microservices/smoke-test.sh`) after every batch

---

## Fleet Batch Tracker

| Wave / Batch | Module | Current Boot / JDK | Container Image | Unit Tests (JUnit 5) | Coexistence Smoke Gate | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Phase 0.5** | `coexistence-fixtures/` | SB `1.5.7` / JDK `8` baselines | — | 16 wire fixtures captured | `27/27 PASS` (`migration-batch-0-sb15-baseline`) | **DONE** |
| **Wave 0** | `wave0-starter-template` (`company-boot4-coexistence-starter`) | **SB `4.0.11` / JDK `21`** | Maven library (`1.0.0`) | `4/4 PASS` | Installed to `~/.m2` (incl. Zipkin v1 bridge) | **DONE** |
| **Batch 1** | `support-services/eureka-server` | **SB `4.0.11` / JDK `21`** | `local/eureka-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`migration-batch-1-support-sb4`) | **DONE** |
| **Batch 1** | `support-services/config-service` | **SB `4.0.11` / JDK `21`** | `local/config-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`migration-batch-1-support-sb4`) | **DONE** |
| **Batch 2** | `core-services/Employee-Ratings` | **SB `4.0.11` / JDK `21`** | `local/rating-service:sb4` (`ubi9`) | `4/4 PASS` | `27/27 PASS` (`migration-batch-2-core-sb4`) | **DONE** |
| **Batch 2** | `core-services/Employee-Details` | **SB `4.0.11` / JDK `21`** | `local/employee-service:sb4` (`ubi9`) | `4/4 PASS` | `27/27 PASS` (`migration-batch-2-core-sb4`) | **DONE** |
| **Batch 3** | `core-services/Employee-Salaries` | SB `1.5.7` / JDK `8` | `local/salary-service:sb15` | Pending Batch 3 | Coexisting with SB 4 Batch 1+2 | **PENDING** |
| **Batch 3** | `support-services/zipkin-service` | SB `1.5.7` / JDK `8` | `local/zipkin-server:sb15` -> `openzipkin/zipkin` | Replace in Batch 3 | Receiving v1 spans from both SB 1.5 & SB 4 | **PENDING** |
| **Batch 4** | `core-services/Employee-Composite` | SB `1.5.7` / JDK `8` | `local/composite-service:sb15` | Pending Batch 4 | Calling SB 1.5 Salary + SB 4 Details & Rating | **PENDING** |
| **Batch 4** | `support-services/turbine-service` | SB `1.5.7` / JDK `8` | `local/turbine-server:sb15` (retire in Batch 4) | Retire -> Actuator/Micrometer | Coexisting with SB 4 Batch 1+2 | **PENDING** |

---

## Batch 1 Verification Evidence (`migration-batch-1-support-sb4`)

- **JUnit 5 Tests**: `wave0-starter-template` (`3/3`), `eureka-server` (`2/2`), `config-service` (`2/2`).
- **Live Mixed-Fleet Smoke Suite**: `27 passed, 0 failed` (`test-results/batch-1-smoke-test.txt`).

---

## Batch 2 Verification Evidence (`migration-batch-2-core-sb4`)

### 1. Stack Modernizations Applied (`Employee-Ratings` & `Employee-Details`)
- **OpenRewrite Lift**: Ran `UpgradeToJava21`, `UpgradeSpringBoot_4_0`, and `MigrateToModularStarters` (`4.0.11` / Spring Cloud `2025.1.6`).
- **Hystrix -> Resilience4j**: Replaced `@HystrixCommand` with `@CircuitBreaker` (`resilience4j.circuitbreaker.instances.*` in `application.yml`), preserving exact SB-1.5 fallback JSON payloads (`{"id":999, "rating":"Fallback Rating"}` and `{"id":999, "name":"Fallback Name"}`).
- **Sleuth 1.x -> Micrometer Tracing + Zipkin v1 Bridge**: Replaced `AlwaysSampler` with Micrometer `b3_multi,b3,w3c` propagation and `LegacyZipkinV1BytesMessageSender` so SB 4.0 services report spans directly into the still-frozen SB 1.5 `zipkin-server:1.18.0`.
- **Ribbon `RestTemplate` -> `@HttpExchange` + `@LoadBalanced RestClient`**: Added `RatingClient` (`@GetExchange("/ratings/zipkin")`) in `Employee-Details` with automatic `X-B3-TraceId`, `traceparent`, and `Authorization: Bearer` header forwarding.
- **ELK & OpenShift 4.22**: Added `logstash-logback-encoder:8.1` JSON stdout logging (`traceId`/`spanId` MDC), UBI9 `Containerfile`s, and `k8s/deployment.yaml` manifests (`/actuator/health/liveness` & `/actuator/health/readiness`).

### 2. JUnit 5 Coexistence Unit Tests (JDK 21)
- `wave0-starter-template` (`CoexistenceAutoConfigurationTest`): **4 run, 0 failures** (added Zipkin v2 -> v1 span conversion test).
- `Employee-Ratings` (`RatingServiceCoexistenceTests`): **4 run, 0 failures** (exact SB-1.5 JSON fixture diff, trailing-slash `/ratings/1/`, Resilience4j fallback, incoming Sleuth B3 trace continuation, health probes).
- `Employee-Details` (`EmployeeDetailsCoexistenceTests`): **4 run, 0 failures** (exact SB-1.5 JSON fixture diff, `@RefreshScope` `/employees/67`, Resilience4j fallback, outbound `RestClient` emitting both `X-B3-TraceId` and `traceparent` + `Bearer` token forwarding, health probes).

### 3. Live 50/50 Mixed-Fleet Docker Compose Verification
- **SB 4.0.11 / JDK 21 (`ubi9`)**: `eureka-server`, `config-server`, `employee-rating`, `employee-details`
- **SB 1.5.7 / JDK 8 (`temurin-8`)**: `employee-salary`, `composite-service`, `zipkin-server`, `turbine-server`
- **Cross-Version Call Chains Verified**:
  - `GET /composite/1`: SB 1.5 `composite-service` -> SB 1.5 `employee-salary` + **SB 4.0 `employee-details`** + **SB 4.0 `employee-rating`**.
  - `GET /zipkin-test`: SB 1.5 `composite` -> SB 1.5 `salary` -> **SB 4.0 `details`** -> **SB 4.0 `rating`**, with all 4 services recording spans in SB 1.5 `zipkin-server`.
- **End-to-End Smoke Suite (`./microservices/smoke-test.sh`)**: **`27 passed, 0 failed`** (`test-results/batch-2-smoke-test.txt`).
