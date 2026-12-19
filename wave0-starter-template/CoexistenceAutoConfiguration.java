package com.company.coexistence.config;

import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.filter.UrlHandlerFilter;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Configuration
public class CoexistenceAutoConfiguration {

    @Bean
    public UrlHandlerFilter urlHandlerFilter() {
        return UrlHandlerFilter.trailingSlashHandler("/**")
                .wrapRequest()
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(@Value("${app.security.jwt-secret}") String legacySecret) {
        byte[] secretBytes = legacySecret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            // POST_MIGRATION_DEBT: Rotate HS256 secret >= 32 bytes once SB-1.5 is retired
            System.err.println("WARNING: Legacy HS256 secret < 32 bytes; using JCA key fallback.");
        }
        SecretKeySpec keySpec = new SecretKeySpec(secretBytes, "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(keySpec).build();
    }

    @Bean
    public JacksonJsonMessageConverter rabbitMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setTrustedPackages("com.company.dto.*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
