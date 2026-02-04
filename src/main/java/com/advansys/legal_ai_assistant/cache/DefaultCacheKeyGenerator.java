package com.advansys.legal_ai_assistant.cache;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class DefaultCacheKeyGenerator implements CacheKeyGenerator {

    private final CacheConfig cacheConfig;

    public DefaultCacheKeyGenerator(CacheConfig cacheConfig) {
        this.cacheConfig = cacheConfig;
    }

    @Override
    public String generate(String namespace, String... parts) {
        String base = buildBase(namespace);
        if (parts == null || parts.length == 0) {
            return base;
        }
        String suffix = Arrays.stream(parts)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(":"));
        if (!StringUtils.hasText(suffix)) {
            return base;
        }
        return base + ":" + suffix;
    }

    @Override
    public String pattern(String namespace, String patternSuffix) {
        String base = buildBase(namespace);
        if (!StringUtils.hasText(patternSuffix)) {
            return base + ":*";
        }
        String normalized = patternSuffix.startsWith(":") ? patternSuffix.substring(1) : patternSuffix;
        return base + ":" + normalized;
    }

    private String buildBase(String namespace) {
        String prefix = StringUtils.hasText(cacheConfig.prefix()) ? cacheConfig.prefix() : "legal-ai";
        String environment = cacheConfig.environment();
        if (StringUtils.hasText(environment)) {
            return prefix + ":" + environment + ":" + namespace;
        }
        return prefix + ":" + namespace;
    }
}
