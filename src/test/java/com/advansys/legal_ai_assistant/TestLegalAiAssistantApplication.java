package com.advansys.legal_ai_assistant;

import org.springframework.boot.SpringApplication;

public class TestLegalAiAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.from(LegalAiAssistantApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
