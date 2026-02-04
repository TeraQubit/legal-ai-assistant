package com.advansys.legal_ai_assistant.cache;

public interface CacheKeyGenerator {

    String generate(String namespace, String... parts);

    String pattern(String namespace, String patternSuffix);
}
