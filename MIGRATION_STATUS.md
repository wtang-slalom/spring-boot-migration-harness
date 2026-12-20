# Spring Boot 1.5 -> 4.0.11 (JDK 21) Migration Status & Test Results

- **Target Runtime**: Spring Boot `4.0.11`, Spring Cloud `2025.1.6`, JDK `21.0.13.1-tem`, Red Hat `ubi9/openjdk-21-runtime`
- **Microservices Branch**: `migration/boot-4-jdk21`
- **Upgrade Strategy**: 2 microservices per batch with live mixed-fleet coexistence verification (`./microservices/smoke-test.sh`) after every batch

---

## Fleet Batch Tracker

| Wave / Batch | Module | Current Boot / JDK | Container Image | Unit Tests (JUnit 5) | Coexistence Smoke Gate | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Phase 0.5** | `coexistence-fixtures/` | SB `1.5.7` / JDK `8` baselines | — | 16 wire fixtures captured | `27/27 PASS` (`3ddc847`) | **DONE** |
| **Wave 0** | `wave0-starter-template` (`company-boot4-coexistence-starter`) | **SB `4.0.11` / JDK `21`** | Maven library (`1.0.0`) | `3/3 PASS` | Installed to `~/.m2` | **DONE** |
| **Batch 1** | `support-services/eureka-server` | **SB `4.0.11` / JDK `21`** | `local/eureka-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`978e20c`) | **DONE** |
| **Batch 1** | `support-services/config-service` | **SB `4.0.11` / JDK `21`** | `local/config-server:sb4` (`ubi9`) | `2/2 PASS` | `27/27 PASS` (`978e20c`) | **DONE** |
| **Batch 2** | `core-services/Employee-Ratings` | SB `1.5.7` / JDK `8` | `local/rating-service:sb15` | Pending Batch 2 | Coexisting with SB 4 Batch 1 | **PENDING** |
| **Batch 2** | `core-services/Employee-Details` | SB `1.5.7` / JDK `8` | `local/employee-service:sb15` | Pending Batch 2 | Coexisting with SB 4 Batch 1 | **PENDING** |
| **Batch 3** | `core-services/Employee-Salaries` | SB `1.5.7` / JDK `8` | `local/salary-service:sb15` | Pending Batch 3 | Coexisting with SB 4 Batch 1 | **PENDING** |
| **Batch 3** | `support-services/zipkin-service` | SB `1.5.7` / JDK `8` | `local/zipkin-server:sb15` -> `openzipkin/zipkin` | Replace in Batch 3 | Coexisting with SB 4 Batch 1 | **PENDING** |
| **Batch 4** | `core-services/Employee-Composite` | SB `1.5.7` / JDK `8` | `local/composite-service:sb15` | Pending Batch 4 | Coexisting with SB 4 Batch 1 | **PENDING** |
| **Batch 4** | `support-services/turbine-service` | SB `1.5.7` / JDK `8` | `local/turbine-server:sb15` (retire in Batch 4) | Retire -> Actuator/Micrometer | Coexisting with SB 4 Batch 1 | **PENDING** |

---

## Batch 1 Verification Evidence (`microservices` commit `978e20c`)

### 1. JUnit 5 Build & Coexistence Unit Tests (JDK 21)
- `wave0-starter-template` (`CoexistenceAutoConfigurationTest`): **3 run, 0 failures**
  - Trailing-slash `UrlHandlerFilter` & RabbitMQ `JacksonJsonMessageConverter` auto-registration
  - Legacy `<32`-byte HS256 `JwtDecoder` fallback (`POST_MIGRATION_DEBT`)
  - `CoexistenceEnvironmentPostProcessor` (`spring.mvc.problemdetails.enabled=false`, `b3_multi,w3c` propagation, `/actuator/health` probes)
- `eureka-server` (`EurekaServerApplicationTests`): **2 run, 0 failures**
  - `/eureka/apps` and `/eureka/apps/` (trailing-slash compatibility for SB 1.5 Eureka 1.x clients)
  - `/actuator/health/liveness` and `/actuator/health/readiness` (`UP`)
- `config-service` (`ConfigServiceApplicationTests`): **2 run, 0 failures**
  - `/employee-details/default`, `/employee-details/default/`, and `/turbine.stream/default` wire-compatible JSON schema
  - `/actuator/health/liveness` and `/actuator/health/readiness` (`UP`)

### 2. Live Mixed-Fleet Docker Compose Verification
- **Containers Running**:
  - `config-server`: `local/config-server:sb4` (`registry.access.redhat.com/ubi9/openjdk-21-runtime`) — `Up (healthy)`
  - `eureka-server`: `local/eureka-server:sb4` (`registry.access.redhat.com/ubi9/openjdk-21-runtime`) — `Up (healthy)`
  - `employee-details`, `employee-rating`, `employee-salary`, `composite-service`, `turbine-server`, `zipkin-server`: `local/*:sb15` (`eclipse-temurin:8-jre`) — `Up (healthy)`
- **End-to-End Smoke Suite (`./microservices/smoke-test.sh`)**: **`27 passed, 0 failed`** (saved in `test-results/batch-1-smoke-test.txt`).
