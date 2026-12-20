package com.company.coexistence.config;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.filter.UrlHandlerFilter;
import zipkin2.reporter.BytesMessageSender;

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

    @Test
    void convertsZipkinV2SpanToLegacyZipkinV1JsonWhenEnabled() {
        contextRunner
                .withPropertyValues("coexistence.zipkin.v1-legacy-mode=true")
                .run(context -> assertThat(context).hasSingleBean(BytesMessageSender.class));

        var sender = new CoexistenceAutoConfiguration.LegacyZipkinV1BytesMessageSender(
                URI.create("http://localhost:9411/api/v1/spans"));
        byte[] v2Span = """
                {"traceId":"463ac35c9f6413ad","id":"a2fb4a1d1a96d312","name":"http get /ratings","timestamp":1700000000000000,"duration":1200,"localEndpoint":{"serviceName":"employee-rating"},"tags":{"http.method":"GET"}}
                """.getBytes(StandardCharsets.UTF_8);
        String v1Json = new String(sender.convertV2SpansToV1Json(List.of(v2Span)), StandardCharsets.UTF_8);
        assertThat(v1Json)
                .contains("\"traceId\":\"463ac35c9f6413ad\"")
                .contains("\"binaryAnnotations\"")
                .contains("\"serviceName\":\"employee-rating\"");
    }
}
