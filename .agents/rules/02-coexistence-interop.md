# Zero-Touch SB-1.5 Coexistence Rules (NO Rebuilds of JDK 8 Services)

## Core Principle
Frozen SB-1.5/JDK 8 services CANNOT be rebuilt or redeployed. ALL wire-protocol adaptation MUST live in SB-4.x (via `company-boot4-coexistence-starter`).

## 1. HTTP, REST & Angular Kendo Compatibility
- **Trailing Slashes**: Register `UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build()` so frozen SB-1.5 Feign clients and Angular routes with trailing slashes never 404.
- **Error Payloads**: Do NOT enable RFC 7807 ProblemDetail (`spring.mvc.problemdetails.enabled=false`). Preserve Boot 1.5 error JSON fields (`server.error.include-message=always`) so legacy Feign `ErrorDecoder`s keep working.
- **Jackson 3 Wire Format**: Match the exact date/timestamp and null-handling format produced by the frozen SB-1.5 service (e.g., configure `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS` if SB-1.5 emitted epoch millis).

## 2. JWT & Auth (Without Rotating SB-1.5 Secrets)
- Reuse the exact existing signing key, `iss`, `aud`, and claim names (`authorities`, `roles`, `user_name`).
- If the legacy HS256 secret is < 32 bytes (rejected by Nimbus JOSE), wire a custom `JwtDecoder` in Wave 0 using JCA `Mac.getInstance("HmacSHA256")` and log a `POST_MIGRATION_DEBT` marker to rotate once SB-1.5 is retired.
- Forward incoming `Authorization: Bearer <token>` headers automatically via a `RestClient.Builder` `ClientHttpRequestInterceptor`.

## 3. Zipkin & Sleuth 1.x Interop
- Use `org.springframework.boot:spring-boot-starter-zipkin`.
- Configure `management.tracing.propagation.consume: b3_multi, b3, w3c` and `produce: b3_multi, w3c` so frozen Sleuth 1.x services receive `X-B3-TraceId` / `X-B3-SpanId`.
- Map any legacy Sleuth 1.x `baggage-*` headers in `management.tracing.baggage.remote-fields`.
- Keep `management.tracing.mdc.trace-id-key` and `span-id-key` identical to existing ELK/Kibana field names.

## 4. RabbitMQ (AMQP 0.9.1) Strict Wire Preservation
- Use `org.springframework.boot:spring-boot-starter-rabbitmq` (AMQP 0.9.1) - NOT AMQP 1.0 starters.
- NEVER change `durable`, `autoDelete`, TTL, or DLX arguments on queues shared with frozen SB-1.5 pods (prevents `PRECONDITION_FAILED` crashes).
- Configure `JacksonJsonMessageConverter` + `DefaultJacksonJavaTypeMapper` to both ACCEPT and EMIT the exact `__TypeId__` class names and date formats expected by frozen SB-1.5 consumers/producers.
- **Java Serialization Check**: If `/fleet-discover` detects `SimpleMessageConverter` (`application/x-java-serialized-object`) on any queue, preserve the exact DTO package name, class name, and `serialVersionUID` in SB-4.x.

## 5. Solr 10 Shared StatefulSet
- Do NOT alter Solr 10 managed schemas or field types. Ensure SolrJ 10 writes identical field names, UTC date strings, and any `_class` fields read by frozen `spring-data-solr` pods.
