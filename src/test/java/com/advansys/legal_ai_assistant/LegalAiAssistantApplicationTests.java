package com.advansys.legal_ai_assistant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LegalAiAssistantApplicationTests {

	@Test
	void contextLoads() {
	}

}
