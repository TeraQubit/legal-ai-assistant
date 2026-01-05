package com.advansys.legal_ai_assistant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@TestPropertySource(properties = {
	"spring.ai.openai.api-key=test-key-for-context-load"
})
class LegalAiAssistantApplicationTests {

	@Test
	void contextLoads() {
	}

}
