package com.advansys.legal_ai_assistant.cache;

import com.advansys.legal_ai_assistant.cache.model.CacheHealth;
import com.advansys.legal_ai_assistant.cache.model.CacheStatistics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

@Service
public class CacheMetricsServiceImpl implements CacheMetricsService {

    private final MeterRegistry meterRegistry;

    public CacheMetricsServiceImpl(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public CacheStatistics getStatistics() {
        long hits = Math.round(counterValue("cache.gets", "result", "hit"));
        long misses = Math.round(counterValue("cache.gets", "result", "miss"));
        long puts = Math.round(counterValue("cache.puts", null, null));
        long total = hits + misses;
        double hitRate = total > 0 ? (double) hits / total : 0.0;
        double missRate = total > 0 ? (double) misses / total : 0.0;
        return new CacheStatistics(hits, misses, puts, hitRate, missRate);
    }

    @Override
    public CacheHealth getHealth() {
        return new CacheHealth(true, getStatistics());
    }

    private double counterValue(String name, String tagKey, String tagValue) {
        Counter counter;
        if (tagKey == null || tagValue == null) {
            counter = meterRegistry.find(name).counter();
        } else {
            counter = meterRegistry.find(name).tag(tagKey, tagValue).counter();
        }
        return counter == null ? 0.0 : counter.count();
    }
}
