package com.company.coexistence.config;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.filter.UrlHandlerFilter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import zipkin2.reporter.BytesMessageSender;
import zipkin2.reporter.Encoding;

@AutoConfiguration
public class CoexistenceAutoConfiguration {

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(UrlHandlerFilter.class)
    public UrlHandlerFilter coexistenceTrailingSlashFilter() {
        return UrlHandlerFilter.trailingSlashHandler("/**")
                .wrapRequest()
                .build();
    }

    @Bean
    @ConditionalOnClass(RestClient.class)
    @ConditionalOnMissingBean(name = "bearerTokenForwardingInterceptor")
    public ClientHttpRequestInterceptor bearerTokenForwardingInterceptor() {
        return (request, body, execution) -> {
            if (!request.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)) {
                RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
                if (attrs instanceof ServletRequestAttributes servletAttrs) {
                    HttpServletRequest incoming = servletAttrs.getRequest();
                    String authHeader = incoming.getHeader(HttpHeaders.AUTHORIZATION);
                    if (authHeader != null && !authHeader.isBlank()) {
                        request.getHeaders().set(HttpHeaders.AUTHORIZATION, authHeader);
                    }
                }
            }
            return execution.execute(request, body);
        };
    }

    /**
     * Bridges Zipkin v2 JSON spans emitted by Micrometer Tracing into Zipkin v1 JSON format
     * (POST /api/v1/spans) while legacy SB-1.5 embedded zipkin-server 1.x is still live.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(BytesMessageSender.class)
    @ConditionalOnProperty(name = "coexistence.zipkin.v1-legacy-mode", havingValue = "true")
    static class LegacyZipkinV1Configuration {

        @Bean
        public BytesMessageSender legacyZipkinV1Sender(
                @Value("${coexistence.zipkin.v1-endpoint:http://zipkin-server:9411/api/v1/spans}") String v1Endpoint) {
            return new LegacyZipkinV1BytesMessageSender(URI.create(v1Endpoint));
        }
    }

    static class LegacyZipkinV1BytesMessageSender implements BytesMessageSender {
        private final URI endpoint;
        private final HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        private final JsonMapper mapper = JsonMapper.builder().build();

        LegacyZipkinV1BytesMessageSender(URI endpoint) {
            this.endpoint = endpoint;
        }

        @Override
        public Encoding encoding() {
            return Encoding.JSON;
        }

        @Override
        public int messageMaxBytes() {
            return 512 * 1024;
        }

        @Override
        public int messageSizeInBytes(List<byte[]> encodedSpans) {
            return Encoding.JSON.listSizeInBytes(encodedSpans);
        }

        @Override
        public int messageSizeInBytes(int encodedSizeInBytes) {
            return Encoding.JSON.listSizeInBytes(encodedSizeInBytes);
        }

        @Override
        public void send(List<byte[]> encodedV2Spans) throws IOException {
            if (encodedV2Spans.isEmpty()) {
                return;
            }
            byte[] v1Payload = convertV2SpansToV1Json(encodedV2Spans);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(endpoint)
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(v1Payload))
                    .build();
            try {
                HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
                if (response.statusCode() >= 400) {
                    throw new IOException("Zipkin v1 endpoint returned HTTP " + response.statusCode());
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted sending spans to Zipkin v1", ex);
            }
        }

        byte[] convertV2SpansToV1Json(List<byte[]> encodedV2Spans) {
            List<Map<String, Object>> v1Spans = new ArrayList<>(encodedV2Spans.size());
            for (byte[] rawSpan : encodedV2Spans) {
                Map<String, Object> v2 = mapper.readValue(rawSpan, new TypeReference<Map<String, Object>>() {});
                Map<String, Object> v1 = new LinkedHashMap<>();
                // Zipkin 1.x requires 16-hex-char (64-bit) or 32-hex-char traceId and 16-hex-char id
                copyIfPresent(v2, v1, "traceId");
                copyIfPresent(v2, v1, "id");
                copyIfPresent(v2, v1, "parentId");
                v1.put("name", v2.getOrDefault("name", "unknown"));
                copyIfPresent(v2, v1, "timestamp");
                copyIfPresent(v2, v1, "duration");

                Object localEndpointObj = v2.get("localEndpoint");
                Map<String, Object> endpoint = new LinkedHashMap<>();
                if (localEndpointObj instanceof Map<?, ?> le) {
                    Object svc = le.get("serviceName");
                    endpoint.put("serviceName", svc != null ? svc.toString() : "unknown");
                    if (le.get("ipv4") != null) {
                        endpoint.put("ipv4", le.get("ipv4"));
                    }
                } else {
                    endpoint.put("serviceName", "unknown");
                }

                List<Map<String, Object>> binaryAnnotations = new ArrayList<>();
                Map<String, Object> lc = new LinkedHashMap<>();
                lc.put("key", "lc");
                lc.put("value", "boot4");
                lc.put("endpoint", endpoint);
                binaryAnnotations.add(lc);

                Object tagsObj = v2.get("tags");
                if (tagsObj instanceof Map<?, ?> tags) {
                    for (Map.Entry<?, ?> entry : tags.entrySet()) {
                        Map<String, Object> ba = new LinkedHashMap<>();
                        ba.put("key", String.valueOf(entry.getKey()));
                        ba.put("value", String.valueOf(entry.getValue()));
                        ba.put("endpoint", endpoint);
                        binaryAnnotations.add(ba);
                    }
                }
                v1.put("binaryAnnotations", binaryAnnotations);
                v1Spans.add(v1);
            }
            return mapper.writeValueAsBytes(v1Spans);
        }

        private static void copyIfPresent(Map<String, Object> src, Map<String, Object> dst, String key) {
            Object val = src.get(key);
            if (val != null) {
                dst.put(key, val);
            }
        }

        @Override
        public void close() {
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
            "org.springframework.security.oauth2.jwt.JwtDecoder",
            "org.springframework.security.oauth2.jwt.NimbusJwtDecoder"
    })
    static class LegacyJwtConfiguration {
        @Bean
        @ConditionalOnProperty(name = "app.security.jwt-secret")
        @ConditionalOnMissingBean(JwtDecoder.class)
        public JwtDecoder jwtDecoder(@Value("${app.security.jwt-secret}") String legacySecret) {
            byte[] secretBytes = legacySecret.getBytes(StandardCharsets.UTF_8);
            if (secretBytes.length < 32) {
                // POST_MIGRATION_DEBT: Rotate HS256 secret >= 32 bytes once SB-1.5 is retired
                System.err.println("POST_MIGRATION_DEBT: Legacy HS256 secret < 32 bytes; using JCA SecretKeySpec fallback.");
            }
            SecretKeySpec keySpec = new SecretKeySpec(secretBytes, "HmacSHA256");
            return NimbusJwtDecoder.withSecretKey(keySpec)
                    .macAlgorithm(MacAlgorithm.HS256)
                    .build();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.amqp.support.converter.JacksonJsonMessageConverter")
    static class LegacyRabbitConfiguration {
        @Bean
        @ConditionalOnMissingBean(JacksonJsonMessageConverter.class)
        public JacksonJsonMessageConverter rabbitMessageConverter() {
            JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
            DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
            typeMapper.setTrustedPackages(
                    "com.company.*", "com.employee.*", "com.salary.*",
                    "com.rating.*", "com.composite.*", "java.util", "java.lang"
            );
            converter.setJavaTypeMapper(typeMapper);
            return converter;
        }
    }
}
