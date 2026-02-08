package com.advansys.legal_ai_assistant.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import java.nio.charset.StandardCharsets;
import net.logstash.logback.encoder.LogstashEncoder;
import net.logstash.logback.mask.MaskingJsonGeneratorDecorator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogSanitizationTest {

    @Test
    void shouldRedactSensitivePatterns() {
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        LogstashEncoder encoder = new LogstashEncoder();
        encoder.setContext(context);
        encoder.setCustomFields("{\"app\":\"legal-ai-assistant\"}");

        MaskingJsonGeneratorDecorator decorator = new MaskingJsonGeneratorDecorator();
        decorator.setDefaultMask("***");
        decorator.addValue("secret");
        decorator.addValue("abc123");
        decorator.addValue("xyz789");
        decorator.start();

        encoder.setJsonGeneratorDecorator(decorator);
        encoder.start();

        LoggingEvent event = new LoggingEvent();
        event.setLoggerContext(context);
        event.setLevel(Level.INFO);
        event.setLoggerName("com.advansys.legal_ai_assistant.logging.LogSanitizationTest");
        event.setMessage("password=secret apiKey=abc123 token=xyz789");
        event.setThreadName("test-thread");
        event.setTimeStamp(System.currentTimeMillis());

        String json = new String(encoder.encode(event), StandardCharsets.UTF_8);

        assertThat(json).doesNotContain("secret");
        assertThat(json).doesNotContain("abc123");
        assertThat(json).doesNotContain("xyz789");
        assertThat(json).contains("***");
    }
}