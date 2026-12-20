package com.company.coexistence.config;

import java.nio.charset.StandardCharsets;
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
