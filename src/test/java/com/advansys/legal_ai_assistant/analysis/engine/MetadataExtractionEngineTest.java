package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class MetadataExtractionEngineTest {

    @Test
    void extractMetadata_shouldReturnStructuredOutput() {
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder builder = Mockito.mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(chatClient);

        ContractMetadata metadata = new ContractMetadata(List.of(), null, null, List.of());
        when(chatClient.prompt().user(anyString()).call().entity(ArgumentMatchers.<ParameterizedTypeReference<ContractMetadata>>any()))
            .thenReturn(metadata);

        MetadataExtractionEngine engine = new MetadataExtractionEngine(builder);
        ContractMetadata result = engine.extractMetadata("Contract between A and B");

        assertEquals(metadata, result);
    }
}
