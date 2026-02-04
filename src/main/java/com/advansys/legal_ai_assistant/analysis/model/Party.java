package com.advansys.legal_ai_assistant.analysis.model;

import java.io.Serializable;
import java.util.List;

/**
 * Contract party details.
 */
public record Party(
    String name,
    PartyRole role,
    PartyType type,
    List<String> aliases
) implements Serializable {
}
