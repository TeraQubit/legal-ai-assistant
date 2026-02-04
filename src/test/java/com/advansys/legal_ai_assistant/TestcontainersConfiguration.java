package com.advansys.legal_ai_assistant;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	private static final PostgreSQLContainer<?> POSTGRES_CONTAINER =
			new PostgreSQLContainer<>(DockerImageName.parse("pgvector/pgvector:pg16"));

	private static final GenericContainer<?> REDIS_CONTAINER =
			new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
				.withExposedPorts(6379);

	static {
		POSTGRES_CONTAINER.start();
		REDIS_CONTAINER.start();
		System.setProperty("spring.data.redis.host", REDIS_CONTAINER.getHost());
		System.setProperty("spring.data.redis.port", String.valueOf(REDIS_CONTAINER.getMappedPort(6379)));
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer<?> pgvectorContainer() {
		return POSTGRES_CONTAINER;
	}

	public static String redisHost() {
		return REDIS_CONTAINER.getHost();
	}

	public static Integer redisPort() {
		return REDIS_CONTAINER.getMappedPort(6379);
	}

}
