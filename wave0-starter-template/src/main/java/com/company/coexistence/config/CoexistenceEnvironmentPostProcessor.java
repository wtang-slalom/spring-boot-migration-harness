package com.company.coexistence.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Applies low-precedence Spring Boot 1.5 coexistence defaults so migrated Boot 4 services
 * preserve non-ProblemDetail JSON error bodies, epoch/ISO wire behavior, health probes,
 * and B3 + W3C Zipkin propagation out of the box.
 */
public class CoexistenceEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "companyBoot4CoexistenceDefaults";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> defaults = new LinkedHashMap<>();
        // Preserve SB-1.5 error schema (no RFC 7807 ProblemDetail)
        defaults.put("spring.mvc.problemdetails.enabled", "false");
        defaults.put("server.error.include-message", "always");
        // Enable Kubernetes / OpenShift 4.22 liveness & readiness probes + Actuator endpoints
        defaults.put("management.endpoint.health.probes.enabled", "true");
        defaults.put("management.endpoints.web.exposure.include", "health,info,refresh,metrics,circuitbreakers");
        // Preserve Sleuth 1.x B3 headers alongside W3C traceparent
        defaults.put("management.tracing.sampling.probability", "1.0");
        defaults.put("management.tracing.propagation.consume", "b3_multi,b3,w3c");
        defaults.put("management.tracing.propagation.produce", "b3_multi,w3c");

        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }
}
