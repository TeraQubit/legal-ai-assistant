package com.advansys.legal_ai_assistant.cache;

import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CacheKeyGeneratorTest {

    @Test
    void generate_shouldIncludePrefixEnvironmentAndParts() {
        CacheConfig config = new CacheConfig("legal-ai", "local", Duration.ofHours(1));
        DefaultCacheKeyGenerator generator = new DefaultCacheKeyGenerator(config);

        String key = generator.generate(CacheNames.CHAT, "user-1", "session-1", "hash");

        assertThat(key).isEqualTo("legal-ai:local:chat:user-1:session-1:hash");
    }

    @Test
    void generate_shouldHandleMissingEnvironment() {
        CacheConfig config = new CacheConfig("legal-ai", "", Duration.ofHours(1));
        DefaultCacheKeyGenerator generator = new DefaultCacheKeyGenerator(config);

        String key = generator.generate(CacheNames.QUERY, "hash");

        assertThat(key).isEqualTo("legal-ai:query:hash");
    }

    @Test
    void pattern_shouldAppendWildcardWhenMissing() {
        CacheConfig config = new CacheConfig("legal-ai", "local", Duration.ofHours(1));
        DefaultCacheKeyGenerator generator = new DefaultCacheKeyGenerator(config);

        String pattern = generator.pattern(CacheNames.ANALYSIS, "*");

        assertThat(pattern).isEqualTo("legal-ai:local:analysis:*");
    }
}
