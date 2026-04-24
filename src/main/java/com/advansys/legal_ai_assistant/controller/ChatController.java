package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.cache.CachedChatService;
import com.advansys.legal_ai_assistant.dto.ChatRequest;
import com.advansys.legal_ai_assistant.dto.ChatResponse;
import com.advansys.legal_ai_assistant.dto.LanguageCode;
import com.advansys.legal_ai_assistant.metrics.QueryMetricsService;
import com.advansys.legal_ai_assistant.service.AgentOrchestratorService;
import com.advansys.legal_ai_assistant.util.AuthenticationHelper;
import com.advansys.legal_ai_assistant.util.SessionIdUtils;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

@Controller
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final AgentOrchestratorService orchestratorService;
    private final CachedChatService cachedChatService;
    private final AuthenticationHelper authenticationHelper;
    private final QueryMetricsService queryMetricsService;

    public ChatController(AgentOrchestratorService orchestratorService,
                          CachedChatService cachedChatService,
                          AuthenticationHelper authenticationHelper,
                          QueryMetricsService queryMetricsService) {
        this.orchestratorService = orchestratorService;
        this.cachedChatService = cachedChatService;
        this.authenticationHelper = authenticationHelper;
        this.queryMetricsService = queryMetricsService;
    }

    @GetMapping("/")
    public String index() {
        return "chat";
    }

    @PostMapping(value = "/api/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ResponseBody
    public Flux<String> streamChat(@RequestBody ChatRequest request) {
        var user = authenticationHelper.requireCurrentUser();
        String userSessionId = SessionIdUtils.buildUserSessionId(user.getId(), request.sessionId());
        queryMetricsService.recordQuery("chat");
        long startNanos = System.nanoTime();
        log.info("[CONTROLLER] ===== STREAM CHAT REQUEST START =====");
        log.info("[CONTROLLER] User: {}, Session: {}, Message: {}", user.getId(), userSessionId, request.message());

        if (request.message() == null || request.message().trim().isEmpty()) {
            log.warn("[CONTROLLER] Empty message received");
            return Flux.just("{\"error\":\"Message cannot be empty\"}");
        }

        return cachedChatService.streamChat(request.sessionId(), user.getId(), request.message(), parseLanguage(request.outputLanguage()))
            // SSE protocol treats bare newlines as event terminators, so any
            // newline in a chunk would break the SSE data field and lose content.
            // Encode newlines as a Unicode placeholder that the frontend decodes.
            .map(chunk -> chunk != null ? chunk.replace("\n", "\u2028") : "")
            .doOnSubscribe(s -> {
                log.info("[CONTROLLER] ===== SUBSCRIBED TO ORCHESTRATOR STREAM =====");
                log.info("[CONTROLLER] Session: {}", userSessionId);
            })
            .doOnNext(chunk -> {
                log.debug("[CONTROLLER] Chunk received - Length: {}, Content: [{}]",
                    chunk != null ? chunk.length() : 0, chunk);
            })
            .doOnComplete(() -> {
                log.info("[CONTROLLER] ===== STREAM COMPLETED SUCCESSFULLY =====");
            })
            .doOnError(error -> {
                log.error("[CONTROLLER] ===== STREAM ERROR =====");
                log.error("[CONTROLLER] Session: {}", userSessionId);
                log.error("[CONTROLLER] Error: {}", error.getMessage(), error);
            })
            .doFinally(signal -> {
                Duration duration = Duration.ofNanos(System.nanoTime() - startNanos);
                queryMetricsService.recordQueryDuration("chat", false, duration);
            })
            .concatWith(Flux.just("[DONE]"))
            .onErrorResume(error -> {
                log.error("[CONTROLLER] ===== ERROR RESUME - SENDING ERROR TO CLIENT =====");
                log.error("[CONTROLLER] Error: {}", error.getMessage());
                return Flux.just("Error: " + error.getMessage());
            });
    }

    @PostMapping("/api/chat/route")
    @ResponseBody
    public ChatResponse getRoute(@RequestBody ChatRequest request) {
        try {
            var agentType = orchestratorService.getRouteForQuery(request.message());
            return ChatResponse.success(agentType.getDisplayName(), agentType.name());
        } catch (Exception e) {
            log.error("Error getting route", e);
            return ChatResponse.error(e.getMessage());
        }
    }

    private String escapeJson(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r")
                   .replace("\t", "\\t");
    }

    private LanguageCode parseLanguage(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LanguageCode.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}