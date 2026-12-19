---
name: migrate-service
description: Migrates a single Spring Boot 1.5/JDK 8 microservice to Spring Boot 4.x/JDK 21+ with OpenShift 4.22 and strict coexistence rules.
---

# Single-Service Migration Playbook

## Phase 0.5: Capture Frozen SB-1.5 Wire Fixtures (Read-Only from DEV)
Before modifying code, populate `./coexistence-fixtures/<service-name>/` with real baselines:
1. Capture sample REST JSON responses (200 + 4xx/5xx error payloads) from the running SB-1.5 `DEV` pod.
2. Capture a redacted SB-1.5 JWT and verify its signing algorithm + key length.
3. Sample 1-2 raw RabbitMQ messages (headers including `__TypeId__` + JSON body) from `DEV` queues.

## Phase 1: Baseline & Deterministic Lift
1. Verify clean git status and create branch `migration/boot-4-jdk21`.
2. Record existing REST endpoints, Actuator paths, and `application*.yml` properties for Solr, RabbitMQ, and ELK.
3. Run `../scripts/run-openrewrite.sh .`.

## Phase 2: Agentic Compile-Test-Fix Loop (Max 8 Iterations)
1. Run `JAVA_HOME=$JAVA_21_HOME mvn test-compile`.
2. Apply fixes strictly following `.agents/rules/01-stack-mappings.md` and `02-coexistence-interop.md`:
   - **Solr 10**: Replace `spring-data-solr` repositories/templates with native SolrJ 10 clients.
   - **Security**: Convert `WebSecurityConfigurerAdapter` to `SecurityFilterChain`.
   - **Tracing (Sleuth)**: Remove Sleuth imports and switch to `io.micrometer.tracing.Tracer` / `Span`.
   - **Resilience (Hystrix)**: Replace `@HystrixCommand` and `HystrixRuntimeException` with Resilience4j `@CircuitBreaker` and `CallNotPermittedException`.
   - **HTTP Clients (Feign)**: Replace `@FeignClient` + `FeignException` with `@HttpExchange` + `RestClientResponseException`.
   - **Tests**: Replace `@MockBean` with `@MockitoBean` and JUnit 4 runners with JUnit 5 `@ExtendWith`.
3. Run `JAVA_HOME=$JAVA_21_HOME mvn test` and iterate until all unit tests pass.

## Phase 2.5: Mixed-Fleet Coexistence Gate
Verify compatibility using captured Phase 0.5 fixtures:
1. **Zipkin B3 Test**: Send a mock request with `X-B3-TraceId` and `X-B3-SpanId`; assert outbound `RestClient` emits the SAME `X-B3-TraceId` AND `traceparent`, and `traceId` appears in JSON logs.
2. **JWT Compatibility Test**: Replay captured SB-1.5 JWT fixtures against secured endpoints; assert expected `GrantedAuthority` extraction and 200/401/403 behavior.
3. **RabbitMQ Round-Trip Test**: Deserialize raw JSON payloads produced by SB-1.5 (including `__TypeId__` and date fields) using Boot 4 `JacksonJsonMessageConverter`.
4. **JSON Contract Check**: Diff Boot 4 REST responses against SB-1.5 JSON fixtures.

## Phase 3: OpenShift 4.22 & Container Modernization
1. Update `Dockerfile`/`Containerfile` to `registry.access.redhat.com/ubi9/openjdk-21-runtime` with `-XX:MaxRAMPercentage=75.0`.
2. Update deployment manifests:
   - Point liveness/readiness probes to `/actuator/health/liveness` and `/actuator/health/readiness`.
   - Confirm Solr, RabbitMQ, and ELK hostnames remain namespace-relative.
3. Run `oc apply -f k8s/ --namespace=dev --dry-run=server`.

## Phase 4: Structured Output
Return a JSON summary with: `service`, `status` (`PASS`/`NEEDS_REVIEW`), `solr_migrated`, `tests_passed`, `coexistence_verified`, and `pr_branch`.
