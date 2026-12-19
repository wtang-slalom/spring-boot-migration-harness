---
name: fleet-discover
description: Scans repos, identifies obsolete libraries (Sleuth, Hystrix, Feign, Solr), and generates waves in fleet-manifest.yaml
---

# /fleet-discover Playbook

1. **Scan Directories**: Iterate over `./repos/*` looking for `pom.xml` or `build.gradle`.
2. **Detect Tech Stack**:
   - Trace Client: `spring-cloud-starter-sleuth` or `spring-cloud-starter-zipkin`
   - Circuit Breaker: `spring-cloud-starter-netflix-hystrix`
   - HTTP Client: `spring-cloud-starter-openfeign`
   - Solr Client: `spring-data-solr`
   - RabbitMQ: `spring-boot-starter-amqp` with `SimpleMessageConverter`
3. **Assess Risk & Wave Placement**:
   - **Wave 0**: Shared internal common starters & library POMs.
   - **Wave 1 (Low Risk)**: Leaf REST microservices with minimal dependencies.
   - **Wave 2 (Medium Risk)**: Services consuming RabbitMQ, Solr, or Hystrix.
   - **Wave 3 (High Risk)**: Gateway/BFF services that handle Angular Kendo UI traffic, JWT, and routing.
4. **Generate `fleet-manifest.yaml`**: Write the structured inventory containing repository path, detected items, and assigned wave.
