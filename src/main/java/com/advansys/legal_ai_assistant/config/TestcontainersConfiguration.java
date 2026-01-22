package com.advansys.legal_ai_assistant.config;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Testcontainers configuration for local development without Docker Compose.
 * Only active when the "testcontainers" profile is enabled.
 *
 * For normal development with docker-compose, this configuration is disabled
 * and the application uses the database defined in application.properties.
 */
@Configuration(proxyBeanMethods = false)
@Profile("testcontainers")
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(DockerImageName.parse("pgvector/pgvector:pg17"))
                .withDatabaseName("legal_ai")
                .withUsername("postgres")
                .withPassword("postgres");
    }
}