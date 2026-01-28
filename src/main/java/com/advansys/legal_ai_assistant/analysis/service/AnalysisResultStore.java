package com.advansys.legal_ai_assistant.analysis.service;

import com.advansys.legal_ai_assistant.analysis.model.AnalysisJob;
import com.advansys.legal_ai_assistant.analysis.model.ComparisonJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Session-scoped in-memory store for analysis and comparison jobs.
 */
@Service
public class AnalysisResultStore {

    private static final Logger log = LoggerFactory.getLogger(AnalysisResultStore.class);

    private final ConcurrentHashMap<String, List<AnalysisJob>> analysisJobs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<ComparisonJob>> comparisonJobs = new ConcurrentHashMap<>();

    public void addJob(AnalysisJob job) {
        analysisJobs.compute(job.getSessionId(), (key, jobs) -> {
            if (jobs == null) {
                jobs = Collections.synchronizedList(new ArrayList<>());
            }
            jobs.add(job);
            log.debug("Added analysis job '{}' to session '{}'", job.getId(), job.getSessionId());
            return jobs;
        });
    }

    public AnalysisJob getJob(String sessionId, String userId, UUID jobId) {
        List<AnalysisJob> jobs = analysisJobs.get(sessionId);
        if (jobs == null) {
            return null;
        }
        return jobs.stream()
            .filter(job -> matchesUser(job.getUserId(), userId))
            .filter(job -> job.getId().equals(jobId))
            .findFirst()
            .orElse(null);
    }

    public List<AnalysisJob> getJobs(String sessionId, String userId) {
        List<AnalysisJob> jobs = analysisJobs.get(sessionId);
        if (jobs == null) {
            return Collections.emptyList();
        }
        return jobs.stream()
            .filter(job -> matchesUser(job.getUserId(), userId))
            .collect(Collectors.toList());
    }

    public void updateJob(String sessionId, AnalysisJob updatedJob) {
        List<AnalysisJob> jobs = analysisJobs.get(sessionId);
        if (jobs == null) {
            return;
        }
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).getId().equals(updatedJob.getId())) {
                jobs.set(i, updatedJob);
                log.debug("Updated analysis job '{}' in session '{}'", updatedJob.getId(), sessionId);
                return;
            }
        }
    }

    public void addComparisonJob(ComparisonJob job) {
        comparisonJobs.compute(job.getSessionId(), (key, jobs) -> {
            if (jobs == null) {
                jobs = Collections.synchronizedList(new ArrayList<>());
            }
            jobs.add(job);
            log.debug("Added comparison job '{}' to session '{}'", job.getId(), job.getSessionId());
            return jobs;
        });
    }

    public ComparisonJob getComparisonJob(String sessionId, String userId, UUID jobId) {
        List<ComparisonJob> jobs = comparisonJobs.get(sessionId);
        if (jobs == null) {
            return null;
        }
        return jobs.stream()
            .filter(job -> matchesUser(job.getUserId(), userId))
            .filter(job -> job.getId().equals(jobId))
            .findFirst()
            .orElse(null);
    }

    public List<ComparisonJob> getComparisonJobs(String sessionId, String userId) {
        List<ComparisonJob> jobs = comparisonJobs.get(sessionId);
        if (jobs == null) {
            return Collections.emptyList();
        }
        return jobs.stream()
            .filter(job -> matchesUser(job.getUserId(), userId))
            .collect(Collectors.toList());
    }

    public void updateComparisonJob(String sessionId, ComparisonJob updatedJob) {
        List<ComparisonJob> jobs = comparisonJobs.get(sessionId);
        if (jobs == null) {
            return;
        }
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).getId().equals(updatedJob.getId())) {
                jobs.set(i, updatedJob);
                log.debug("Updated comparison job '{}' in session '{}'", updatedJob.getId(), sessionId);
                return;
            }
        }
    }

    private boolean matchesUser(String documentUserId, String userId) {
        return userId == null || Objects.equals(documentUserId, userId);
    }
}
