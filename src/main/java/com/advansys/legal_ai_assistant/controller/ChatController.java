package com.advansys.legal_ai_assistant.controller;

import com.advansys.legal_ai_assistant.dto.ChatRequest;
import com.advansys.legal_ai_assistant.dto.ChatResponse;
import com.advansys.legal_ai_assistant.service.AgentOrchestratorService;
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

    public ChatController(AgentOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @GetMapping("/")
    public String index() {
        return "chat";
    }

    @PostMapping(value = "/api/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @ResponseBody
    public Flux<String> streamChat(@RequestBody ChatRequest request) {
        log.info("[CONTROLLER] Streaming chat request from session: {}", request.sessionId());

        if (request.message() == null || request.message().trim().isEmpty()) {
            return Flux.just("{\"error\":\"Message cannot be empty\"}");
        }

        return orchestratorService.streamRequest(request.sessionId(), request.message())
            .doOnSubscribe(s -> log.info("[CONTROLLER] Subscribed to orchestrator stream"))
            .doOnNext(chunk -> log.info("[CONTROLLER] Received chunk from orchestrator: [{}]", chunk))
            .concatWith(Flux.just("[DONE]"))
            .doOnComplete(() -> log.info("[CONTROLLER] Stream completed, sent [DONE]"))
            .doOnError(error -> log.error("[CONTROLLER] Error in stream", error))
            .onErrorResume(error -> Flux.just("Error: " + error.getMessage()));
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
}