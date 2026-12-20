package com.company.coexistence.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.filter.UrlHandlerFilter;

import static org.assertj.core.api.Assertions.assertThat;

class CoexistenceAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CoexistenceAutoConfiguration.class));

    @Test
    void registersTrailingSlashFilterAndRabbitConverterByDefault() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(UrlHandlerFilter.class);
            assertThat(context).hasSingleBean(JacksonJsonMessageConverter.class);
            assertThat(context).doesNotHaveBean(JwtDecoder.class);
        });
    }

    @Test
    void registersLegacyJwtDecoderWhenSecretConfigured() {
        contextRunner
                .withPropertyValues("app.security.jwt-secret=short-sb15-secret")
                .run(context -> assertThat(context).hasSingleBean(JwtDecoder.class));
    }

    @Test
    void environmentPostProcessorAppliesBoot15CoexistenceDefaults() {
        MockEnvironment env = new MockEnvironment();
        new CoexistenceEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.mvc.problemdetails.enabled")).isEqualTo("false");
        assertThat(env.getProperty("server.error.include-message")).isEqualTo("always");
        assertThat(env.getProperty("management.endpoint.health.probes.enabled")).isEqualTo("true");
        assertThat(env.getProperty("management.tracing.propagation.produce")).isEqualTo("b3_multi,w3c");
    }
}
