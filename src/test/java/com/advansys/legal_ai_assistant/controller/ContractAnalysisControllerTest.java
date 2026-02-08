package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonJob;
import com.advansys.legal_ai_assistant.analysis.service.ContractComparisonService;
import com.advansys.legal_ai_assistant.cache.CachedAnalysisService;
import com.advansys.legal_ai_assistant.metrics.QueryMetricsService;
import com.advansys.legal_ai_assistant.model.User;
import com.advansys.legal_ai_assistant.security.JwtAuthenticationFilter;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SuppressWarnings("removal")
@WebMvcTest(ContractAnalysisController.class)
@AutoConfigureMockMvc(addFilters = false)
class ContractAnalysisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CachedAnalysisService cachedAnalysisService;

    @MockBean
    private ContractComparisonService comparisonService;

    @MockBean
    private SessionDocumentStore documentStore;

    @MockBean
    private AuthenticationHelper authenticationHelper;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private QueryMetricsService queryMetricsService;

    @Test
    void analyzeContract_shouldReturnAccepted() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        when(authenticationHelper.requireCurrentUser()).thenReturn(user);

        AnalysisJob job = new AnalysisJob("session-1", "doc-1", user.getId().toString());
        when(cachedAnalysisService.submitAnalysis(anyString(), anyString(), anyString())).thenReturn(job);

        mockMvc.perform(post("/api/contracts/{documentId}/analyze", "doc-1").with(csrf()))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").exists())
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void compareContracts_shouldReturnAccepted() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        when(authenticationHelper.requireCurrentUser()).thenReturn(user);

        ComparisonJob job = new ComparisonJob("session-1", "doc-a", "doc-b", user.getId().toString());
        when(comparisonService.submitComparison(anyString(), anyString(), anyString(), anyString())).thenReturn(job);

        String body = "{\"documentAId\":\"doc-a\",\"documentBId\":\"doc-b\"}";

        mockMvc.perform(post("/api/contracts/compare").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").exists())
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getAnalysisStatus_shouldReturnNotFoundWhenMissing() throws Exception {
        User user = new User();
        user.setId(UUID.randomUUID());
        when(authenticationHelper.requireCurrentUser()).thenReturn(user);
        when(cachedAnalysisService.getJob(anyString(), anyString(), Mockito.any())).thenReturn(null);

        mockMvc.perform(get("/api/contracts/analysis/{jobId}/status", UUID.randomUUID()))
            .andExpect(status().isNotFound());
    }
}
