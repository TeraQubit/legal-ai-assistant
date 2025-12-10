package com.advansys.legal_ai_assistant;

import com.advansys.legal_ai_assistant.config.TestcontainersConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(TestcontainersConfiguration.class)
public class LegalAiAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(LegalAiAssistantApplication.class, args);
	}

}
