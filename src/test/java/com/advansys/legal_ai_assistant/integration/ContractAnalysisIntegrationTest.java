package com.advansys.legal_ai_assistant.integration;

import com.advansys.legal_ai_assistant.TestcontainersConfiguration;
import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.service.ContractAnalysisJobService;
import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SuppressWarnings("removal")
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class ContractAnalysisIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthenticationHelper authenticationHelper;

    @MockBean
    private ContractAnalysisJobService analysisJobService;

    @Test
    void analyzeContract_shouldReturnJobId() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        when(authenticationHelper.requireCurrentUser()).thenReturn(user);

        AnalysisJob job = new AnalysisJob("session-1", "doc-1", user.getId().toString());
        when(analysisJobService.submitAnalysis(anyString(), anyString(), anyString())).thenReturn(job);

        mockMvc.perform(post("/api/contracts/{documentId}/analyze", "doc-1").with(csrf()))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").exists())
            .andExpect(jsonPath("$.status").value("PENDING"));
    }
}
