# Stack-Specific Modernization Rules

- **Spring Boot 4 Modular Starters**: Explicitly add `spring-boot-starter-validation` (no longer transitive via web) and `spring-web` where `spring-boot-starter-json` is used standalone.
- **Solr 10**: `spring-data-solr` is discontinued and incompatible with Boot 3/4. Replace with native Apache SolrJ 10 (`org.apache.solr:solr-solrj`) using `Http2SolrClient` or `HttpJdkSolrClient` wired via a Spring `@Configuration` bean. Keep service hostnames namespace-relative (e.g., `http://solr:8983/solr`) so DEV/QA/UAT/PROD StatefulSets resolve locally.
- **RabbitMQ**: Upgrade to Boot 4 `spring-boot-starter-rabbitmq`. Migrate `Jackson2JsonMessageConverter` to Jackson 3 `JacksonJsonMessageConverter` and verify `spring.rabbitmq.*` properties.
- **ELK**: Emit structured JSON logs to `stdout` using `logstash-logback-encoder` (v8+) for OpenShift log forwarding. Replace any legacy Elasticsearch `TransportClient` with `co.elastic.clients:elasticsearch-java`.
- **Spring Security 7**: Replace `WebSecurityConfigurerAdapter` with `SecurityFilterChain` `@Bean` definitions; preserve CORS headers required by Angular Kendo frontends.
- **Angular / Kendo Contract**: Explicitly preserve Jackson date/time serialization formats and check trailing-slash routes (disabled by default since Boot 3).
- **OpenShift 4.22**: Upgrade base images to `registry.access.redhat.com/ubi9/openjdk-21-runtime`. Enable `management.endpoint.health.probes.enabled=true` and point K8s probes to `/actuator/health/liveness` and `/actuator/health/readiness`.

## Obsoleted Dependencies Replacement Matrix

- **Sleuth -> Micrometer Tracing**:
  - Remove `spring-cloud-starter-sleuth` and `spring.sleuth.*` properties.
  - Add `spring-boot-starter-actuator` + `io.micrometer:micrometer-tracing-bridge-brave` (to preserve B3 `X-B3-TraceId` headers while Boot 1.5 services are still live) or `micrometer-tracing-bridge-otel` once the fleet is fully migrated.
  - Replace `spring.sleuth.sampler.probability` with `management.tracing.sampling.probability`.
  - Verify `logstash-logback-encoder` outputs `traceId` and `spanId` from MDC in JSON logs for ELK.

- **Hystrix -> Resilience4j**:
  - Remove `spring-cloud-starter-netflix-hystrix`, `@EnableHystrix`, `@EnableCircuitBreaker`, and `@HystrixCommand`.
  - Add `org.springframework.cloud:spring-cloud-starter-circuitbreaker-resilience4j`.
  - Convert `@HystrixCommand(fallbackMethod = "...")` to `@CircuitBreaker(name = "<service>", fallbackMethod = "...")` (and add `@Retry` / `@TimeLimiter` if timeouts/retries were configured).
  - Migrate `hystrix.command.*` properties in `application*.yml` to `resilience4j.circuitbreaker.instances.*` and `resilience4j.timelimiter.instances.*`.

- **Feign -> Spring `@HttpExchange` (HTTP Interfaces)**:
  - Remove `spring-cloud-starter-openfeign`, `@EnableFeignClients`, and `@FeignClient`.
  - Convert each `@FeignClient` interface into a Spring `@HttpExchange` interface (`@GetExchange`, `@PostExchange`, etc.) backed by `RestClient` and `HttpServiceProxyFactory` (or `@ImportHttpServices`).
  - Keep base URLs namespace-relative for OpenShift 4.22 (e.g., `http://inventory-service:8080`) and attach a `ClientHttpRequestInterceptor` if custom auth headers were previously injected via `RequestInterceptor`.
