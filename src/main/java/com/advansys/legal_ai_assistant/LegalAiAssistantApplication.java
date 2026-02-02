package com.advansys.legal_ai_assistant;

import com.advansys.legal_ai_assistant.config.JwtConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(JwtConfig.class)
public class LegalAiAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(LegalAiAssistantApplication.class, args);
	}

}
