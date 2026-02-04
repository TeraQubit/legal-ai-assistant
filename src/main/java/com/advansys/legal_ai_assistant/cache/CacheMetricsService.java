package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheHealth;
import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;

public interface CacheMetricsService {

    CacheStatistics getStatistics();

    CacheHealth getHealth();
}
