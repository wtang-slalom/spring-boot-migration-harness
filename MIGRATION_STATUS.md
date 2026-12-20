# Spring Boot 1.5 -> 4.0.11 (JDK 21) Migration Status & Test Results

- **Target Runtime**: Spring Boot `4.0.11`, Spring Cloud `2025.1.6`, JDK `21.0.13.1-tem`, Red Hat `ubi9/openjdk-21-runtime`
- **Microservices Branch**: `migration/boot-4-jdk21`
- **Upgrade Strategy**: 2 microservices per batch with live mixed-fleet coexistence verification (`./microservices/smoke-test.sh`) after every batch

---

## Fleet Batch Tracker

| Wave / Batch | Module | Current Boot / JDK | Container Image | Unit Tests (JUnit 5) | Coexistence Smoke Gate | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Phase 0.5** | `coexistence-fixtures/` | SB `1.5.7` / JDK `8` baselines | — | 16 wire fixtures captured | `27/27 PASS` (`migration-batch-0-sb15-baseline`) | **DONE** |
| **Wave 0** | `wave0-starter-template` (`company-boot4-coexistence-starter`) | **SB `4.0.11` / JDK `21`** | Maven library (`1.0.0`) | `4/4 PASS` | Installed to `~/.m2` | **DONE** |
| **Batch 1** | `support-services/eureka-server` | **SB `4.0.11` / JDK `21`** | `local/eureka-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`migration-batch-1-support-sb4`) | **DONE** |
| **Batch 1** | `support-services/config-service` | **SB `4.0.11` / JDK `21`** | `local/config-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`migration-batch-1-support-sb4`) | **DONE** |
| **Batch 2** | `core-services/Employee-Ratings` | **SB `4.0.11` / JDK `21`** | `local/rating-service:sb4` (`ubi9`) | `4/4 PASS` | `27/27 PASS` (`migration-batch-2-core-sb4`) | **DONE** |
| **Batch 2** | `core-services/Employee-Details` | **SB `4.0.11` / JDK `21`** | `local/employee-service:sb4` (`ubi9`) | `4/4 PASS` | `27/27 PASS` (`migration-batch-2-core-sb4`) | **DONE** |
| **Batch 3** | `core-services/Employee-Salaries` | **SB `4.0.11` / JDK `21`** | `local/salary-service:sb4` (`ubi9`) | `4/4 PASS` | `27/27 PASS` (`migration-batch-3-salary-zipkin-sb4`) | **DONE** |
| **Batch 3** | `support-services/zipkin-service` | **Replaced by `openzipkin/zipkin`** | `openzipkin/zipkin:latest` | Built-in `docker-healthcheck` | `27/27 PASS` (ingests v1 Sleuth & v2 Micrometer) | **DONE** |
| **Batch 4** | `core-services/Employee-Composite` | SB `1.5.7` / JDK `8` | `local/composite-service:sb15` | Pending Batch 4 | SB 1.5 BFF calling all 3 SB 4.0 core backends | **PENDING** |
| **Batch 4** | `support-services/turbine-service` | SB `1.5.7` / JDK `8` | `local/turbine-server:sb15` (retire in Batch 4) | Retire -> Actuator/Micrometer | Coexisting with SB 4 Batch 1–3 | **PENDING** |

---

## Batch 1 Verification Evidence (`migration-batch-1-support-sb4`)
- **JUnit 5 Tests**: `wave0-starter-template` (`3/3`), `eureka-server` (`2/2`), `config-service` (`2/2`).
- **Live Mixed-Fleet Smoke Suite**: `27 passed, 0 failed` (`test-results/batch-1-smoke-test.txt`).

---

## Batch 2 Verification Evidence (`migration-batch-2-core-sb4`)
- **JUnit 5 Tests**: `wave0-starter-template` (`4/4`), `Employee-Ratings` (`4/4`), `Employee-Details` (`4/4`).
- **Live Mixed-Fleet Smoke Suite**: `27 passed, 0 failed` (`test-results/batch-2-smoke-test.txt`).

---

## Batch 3 Verification Evidence (`migration-batch-3-salary-zipkin-sb4`)

### 1. Stack Modernizations Applied (`Employee-Salaries` + `zipkin-server`)
- **`Employee-Salaries`**:
  - Lifted via OpenRewrite to **Spring Boot `4.0.11` / Spring Cloud `2025.1.6` / JDK 21**.
  - Replaced `@HystrixCommand` with Resilience4j `@CircuitBreaker` (`{"id":999, "salary":"Fallback Salary"}` preserved byte-for-byte).
  - Replaced Ribbon `LoadBalancerClient` + `RestTemplate` with Spring `@HttpExchange` (`EmployeeDetailsClient` calling `/employees/zipkin`) backed by `@LoadBalanced RestClient` with automatic `X-B3-TraceId`, `traceparent`, and `Authorization: Bearer` header forwarding.
  - Added `logstash-logback-encoder:8.1` JSON stdout logging, UBI9 `Containerfile`, OpenShift 4.22 `k8s/deployment.yaml`, and JUnit 5 `SalaryServiceCoexistenceTests` (`4/4 PASS`).
- **`zipkin-server` -> `openzipkin/zipkin:latest`**:
  - Replaced discontinued embedded `@EnableZipkinServer` (`io.zipkin.java:zipkin-server:1.18.0`) with official `openzipkin/zipkin:latest` container and OpenShift 4.22 `k8s/deployment.yaml`.
  - Switched all 3 SB 4.0 core services (`employee-rating`, `employee-details`, `employee-salary`) to native Boot 4 Zipkin v2 (`management.tracing.export.zipkin.endpoint=http://zipkin-server:9411/api/v2/spans`) while untouched SB 1.5 `composite-service` continues sending Sleuth 1.0 v1 spans (`POST /api/v1/spans`) into the same Zipkin instance.

### 2. Live Mixed-Fleet Docker Compose Verification
- **Modernized (6)**: `eureka-server`, `config-server`, `employee-rating`, `employee-details`, `employee-salary` (SB `4.0.11` / JDK 21 / `ubi9`), plus `zipkin-server` (`openzipkin/zipkin:latest`).
- **Untouched SB 1.5.7 / JDK 8 (2)**: `composite-service` (BFF), `turbine-server`.
- **Cross-Version Call Chains Verified**:
  - `GET /composite/1`: SB 1.5 `composite-service` BFF discovered and aggregated **all 3 SB 4.0 / JDK 21 core services**.
  - `GET /zipkin-test`: SB 1.5 `composite-service` (v1 span) -> SB 4.0 `employee-salary` (v2 span) -> SB 4.0 `employee-details` (v2 span) -> SB 4.0 `employee-rating` (v2 span), with all 4 services verified in `openzipkin/zipkin` (`/api/v2/services`).
- **End-to-End Smoke Suite (`./microservices/smoke-test.sh`)**: **`27 passed, 0 failed`** (`test-results/batch-3-smoke-test.txt`).
