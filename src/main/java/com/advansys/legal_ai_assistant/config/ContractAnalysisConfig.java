package com.advansys.legal_ai_assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for contract analysis.
 */
@Configuration
@ConfigurationProperties(prefix = "contract.analysis")
public class ContractAnalysisConfig {

    private int threadPoolSize = 10;
    private int jobTimeoutMinutes = 5;
    private int cleanupIntervalMinutes = 30;

    private final RiskWeights risk = new RiskWeights();

    public int getThreadPoolSize() {
        return threadPoolSize;
    }

    public void setThreadPoolSize(int threadPoolSize) {
        this.threadPoolSize = threadPoolSize;
    }

    public int getJobTimeoutMinutes() {
        return jobTimeoutMinutes;
    }

    public void setJobTimeoutMinutes(int jobTimeoutMinutes) {
        this.jobTimeoutMinutes = jobTimeoutMinutes;
    }

    public int getCleanupIntervalMinutes() {
        return cleanupIntervalMinutes;
    }

    public void setCleanupIntervalMinutes(int cleanupIntervalMinutes) {
        this.cleanupIntervalMinutes = cleanupIntervalMinutes;
    }

    public RiskWeights getRisk() {
        return risk;
    }

    public static class RiskWeights {
        private int liabilityWeight = 25;
        private int indemnityWeight = 25;
        private int terminationWeight = 15;

        public int getLiabilityWeight() {
            return liabilityWeight;
        }

        public void setLiabilityWeight(int liabilityWeight) {
            this.liabilityWeight = liabilityWeight;
        }

        public int getIndemnityWeight() {
            return indemnityWeight;
        }

        public void setIndemnityWeight(int indemnityWeight) {
            this.indemnityWeight = indemnityWeight;
        }

        public int getTerminationWeight() {
            return terminationWeight;
        }

        public void setTerminationWeight(int terminationWeight) {
            this.terminationWeight = terminationWeight;
        }
    }
}
