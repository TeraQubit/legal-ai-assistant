package com.advansys.legal_ai_assistant.analysis.engine;

import com.advansys.legal_ai_assistant.analysis.model.ContractMetadata;
import com.advansys.legal_ai_assistant.analysis.model.MonetaryValue;
import com.advansys.legal_ai_assistant.analysis.model.Party;
import com.advansys.legal_ai_assistant.analysis.model.PartyRole;
import com.advansys.legal_ai_assistant.analysis.model.PartyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts contract metadata using LLM with a heuristic fallback.
 */
@Component
public class MetadataExtractionEngine {

    private static final Logger log = LoggerFactory.getLogger(MetadataExtractionEngine.class);

    private static final Pattern BETWEEN_PATTERN = Pattern.compile("between\\s+([^,]+)\\s+and\\s+([^,]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MONEY_PATTERN = Pattern.compile("\\$\\s?([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{2})?)");
    private static final Pattern DATE_PATTERN = Pattern.compile("([A-Z][a-z]+\\s+\\d{1,2},\\s+\\d{4})");

    private final ChatClient chatClient;

    public MetadataExtractionEngine(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public ContractMetadata extractMetadata(String contractText) {
        if (contractText == null || contractText.isBlank()) {
            return new ContractMetadata(List.of(), null, null, List.of());
        }
        try {
            return chatClient.prompt()
                .user(buildPrompt(contractText))
                .call()
                .entity(new ParameterizedTypeReference<ContractMetadata>() {});
        } catch (Exception ex) {
            log.debug("Falling back to heuristic metadata extraction: {}", ex.getMessage());
            return heuristicExtraction(contractText);
        }
    }

    private String buildPrompt(String contractText) {
        return """
            Extract contract metadata and return JSON matching the ContractMetadata schema.
            Include parties (name, role, type), effective date, expiration date, and monetary values.

            Contract:
            %s
            """.formatted(contractText);
    }

    private ContractMetadata heuristicExtraction(String contractText) {
        List<Party> parties = new ArrayList<>();
        Matcher between = BETWEEN_PATTERN.matcher(contractText);
        if (between.find()) {
            parties.add(new Party(between.group(1).trim(), PartyRole.FIRST_PARTY, PartyType.ORGANIZATION, List.of()));
            parties.add(new Party(between.group(2).trim(), PartyRole.SECOND_PARTY, PartyType.ORGANIZATION, List.of()));
        }

        LocalDate effectiveDate = extractDate(contractText, "effective");
        LocalDate expirationDate = extractDate(contractText, "expire");

        List<MonetaryValue> monetaryValues = new ArrayList<>();
        Matcher moneyMatcher = MONEY_PATTERN.matcher(contractText);
        while (moneyMatcher.find()) {
            String amountText = moneyMatcher.group(1).replace(",", "");
            monetaryValues.add(new MonetaryValue(new BigDecimal(amountText), "USD", "Amount"));
        }

        return new ContractMetadata(parties, effectiveDate, expirationDate, monetaryValues);
    }

    private LocalDate extractDate(String contractText, String keyword) {
        String lower = contractText.toLowerCase(Locale.ENGLISH);
        int index = lower.indexOf(keyword);
        String searchText = index >= 0 ? contractText.substring(index) : contractText;
        Matcher matcher = DATE_PATTERN.matcher(searchText);
        if (matcher.find()) {
            try {
                return LocalDate.parse(matcher.group(1), DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH));
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }
}
