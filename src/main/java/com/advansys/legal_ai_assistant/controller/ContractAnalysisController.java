package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonJob;
import com.advansys.legal_ai_assistant.dto.AnalysisJobResponse;
import com.advansys.legal_ai_assistant.dto.AnalysisJobResult;
import com.advansys.legal_ai_assistant.dto.AnalysisJobSummary;
import com.advansys.legal_ai_assistant.dto.AnalysisStatusResponse;
import com.advansys.legal_ai_assistant.dto.ComparisonJobResponse;
import com.advansys.legal_ai_assistant.dto.ComparisonJobResult;
import com.advansys.legal_ai_assistant.dto.ComparisonJobSummary;
import com.advansys.legal_ai_assistant.dto.ComparisonRequest;
import com.advansys.legal_ai_assistant.dto.ComparisonStatusResponse;
import com.advansys.legal_ai_assistant.model.SessionDocument;
import com.advansys.legal_ai_assistant.metrics.QueryMetricsService;
import com.advansys.legal_ai_assistant.service.SessionDocumentStore;
import com.advansys.legal_ai_assistant.cache.CachedAnalysisService;
import com.advansys.legal_ai_assistant.analysis.service.ContractComparisonService;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import com.advansys.legal_ai_assistant.util.SessionIdUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * REST controller for contract analysis and comparison endpoints.
 */
@RestController
@RequestMapping("/api/contracts")
public class ContractAnalysisController {

    private static final Logger log = LoggerFactory.getLogger(ContractAnalysisController.class);

    private final CachedAnalysisService cachedAnalysisService;
    private final ContractComparisonService comparisonService;
    private final SessionDocumentStore documentStore;
    private final AuthenticationHelper authenticationHelper;
    private final QueryMetricsService queryMetricsService;

        public ContractAnalysisController(
            CachedAnalysisService cachedAnalysisService,
            ContractComparisonService comparisonService,
            SessionDocumentStore documentStore,
            AuthenticationHelper authenticationHelper,
            QueryMetricsService queryMetricsService) {
        this.cachedAnalysisService = cachedAnalysisService;
        this.comparisonService = comparisonService;
        this.documentStore = documentStore;
        this.authenticationHelper = authenticationHelper;
        this.queryMetricsService = queryMetricsService;
    }

    @PostMapping("/{documentId}/analyze")
    public ResponseEntity<AnalysisJobResponse> analyzeContract(
            @PathVariable String documentId,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());
        queryMetricsService.recordQuery("analysis");

        log.info("Starting analysis for document '{}'", documentId);

        AnalysisJob job = cachedAnalysisService.submitAnalysis(sessionId, documentId, user.getId().toString());
        queryMetricsService.recordAnalysisJob("analysis", job.getStatus().name());
        AnalysisJobResponse response = new AnalysisJobResponse(
            job.getId(),
            job.getStatus(),
            job.getDocumentId(),
            job.getCreatedAt(),
            "Analysis job created"
        );
        log.info("Analysis job '{}' created", job.getId());
        return ResponseEntity.accepted().body(response);
    }

    @GetMapping("/analysis/{jobId}")
    public ResponseEntity<AnalysisJobResult> getAnalysisResult(
            @PathVariable UUID jobId,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        AnalysisJob job = cachedAnalysisService.getJob(sessionId, user.getId().toString(), jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }
        SessionDocument document = documentStore.getDocument(sessionId, user.getId().toString(), job.getDocumentId());
        String documentName = document == null ? null : document.getOriginalFileName();
        AnalysisJobResult result = new AnalysisJobResult(
            job.getId(),
            job.getStatus(),
            job.getDocumentId(),
            documentName,
            job.getCreatedAt(),
            job.getCompletedAt(),
            job.getStageResults(),
            job.getResult(),
            job.getErrorMessage()
        );
        log.info("Returning analysis result for job '{}'", jobId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/analysis/{jobId}/status")
    public ResponseEntity<AnalysisStatusResponse> getAnalysisStatus(
            @PathVariable UUID jobId,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        AnalysisJob job = cachedAnalysisService.getJob(sessionId, user.getId().toString(), jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }
        AnalysisStatusResponse response = new AnalysisStatusResponse(
            job.getId(),
            job.getStatus(),
            job.getCreatedAt(),
            job.getStartedAt(),
            job.getCompletedAt(),
            job.getStageResults(),
            job.getErrorMessage()
        );
        log.info("Returning analysis status for job '{}'", jobId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/analysis/session")
    public ResponseEntity<List<AnalysisJobSummary>> listSessionAnalysisJobs(HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        List<AnalysisJobSummary> summaries = cachedAnalysisService.getJobs(sessionId, user.getId().toString()).stream()
            .map(job -> new AnalysisJobSummary(
                job.getId(),
                job.getStatus(),
                job.getDocumentId(),
                job.getCreatedAt(),
                job.getCompletedAt()
            ))
            .collect(Collectors.toList());

        return ResponseEntity.ok(summaries);
    }

    @PostMapping("/compare")
    public ResponseEntity<ComparisonJobResponse> compareContracts(
            @RequestBody ComparisonRequest request,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());
        queryMetricsService.recordQuery("comparison");

        ComparisonJob job = comparisonService.submitComparison(
            sessionId,
            user.getId().toString(),
            request.documentAId(),
            request.documentBId()
        );
        queryMetricsService.recordAnalysisJob("comparison", job.getStatus().name());

        ComparisonJobResponse response = new ComparisonJobResponse(
            job.getId(),
            job.getStatus(),
            job.getDocumentAId(),
            job.getDocumentBId(),
            job.getCreatedAt(),
            "Comparison job created"
        );
        log.info("Comparison job '{}' created", job.getId());
        return ResponseEntity.accepted().body(response);
    }

    @GetMapping("/comparison/{jobId}")
    public ResponseEntity<ComparisonJobResult> getComparisonResult(
            @PathVariable UUID jobId,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        ComparisonJob job = comparisonService.getJob(sessionId, user.getId().toString(), jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }

        SessionDocument documentA = documentStore.getDocument(sessionId, user.getId().toString(), job.getDocumentAId());
        SessionDocument documentB = documentStore.getDocument(sessionId, user.getId().toString(), job.getDocumentBId());

        ComparisonJobResult result = new ComparisonJobResult(
            job.getId(),
            job.getStatus(),
            job.getDocumentAId(),
            job.getDocumentBId(),
            documentA == null ? null : documentA.getOriginalFileName(),
            documentB == null ? null : documentB.getOriginalFileName(),
            job.getCreatedAt(),
            job.getCompletedAt(),
            job.getResult(),
            job.getErrorMessage()
        );
        log.info("Returning comparison result for job '{}'", jobId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/comparison/{jobId}/status")
    public ResponseEntity<ComparisonStatusResponse> getComparisonStatus(
            @PathVariable UUID jobId,
            HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        ComparisonJob job = comparisonService.getJob(sessionId, user.getId().toString(), jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }

        ComparisonStatusResponse response = new ComparisonStatusResponse(
            job.getId(),
            job.getStatus(),
            job.getCreatedAt(),
            job.getCompletedAt(),
            job.getErrorMessage()
        );
        log.info("Returning comparison status for job '{}'", jobId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/comparison/session")
    public ResponseEntity<List<ComparisonJobSummary>> listSessionComparisons(HttpSession session) {
        var user = authenticationHelper.requireCurrentUser();
        String sessionId = SessionIdUtils.buildUserSessionId(user.getId(), session.getId());

        List<ComparisonJobSummary> summaries = comparisonService.getJobs(sessionId, user.getId().toString()).stream()
            .map(job -> new ComparisonJobSummary(
                job.getId(),
                job.getStatus(),
                job.getDocumentAId(),
                job.getDocumentBId(),
                job.getCreatedAt(),
                job.getCompletedAt()
            ))
            .collect(Collectors.toList());

        return ResponseEntity.ok(summaries);
    }
}
