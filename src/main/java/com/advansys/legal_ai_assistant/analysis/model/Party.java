package com.advansys.legal_ai_assistant.analysis.model;

import java.util.List;

/**
 * Contract party details.
 */
public record Party(
    String name,
    PartyRole role,
    PartyType type,
    List<String> aliases
) {
}
