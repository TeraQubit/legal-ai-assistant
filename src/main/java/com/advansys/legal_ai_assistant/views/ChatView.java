package com.advansys.legal_ai_assistant.views;

import com.advansys.legal_ai_assistant.agent.AgentType;
import com.advansys.legal_ai_assistant.service.AgentOrchestratorService;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.Disposable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Route("")
public class ChatView extends VerticalLayout {

    private static final Logger log = LoggerFactory.getLogger(ChatView.class);

    private final AgentOrchestratorService orchestratorService;
    private final MessageList messageList;
    private final MessageInput messageInput;
    private final Span agentIndicator;
    private final List<MessageListItem> messages;
    private final String sessionId;

    private MessageListItem currentAssistantMessage;
    private Disposable streamSubscription;

    public ChatView(AgentOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
        this.messages = new ArrayList<>();
        this.sessionId = UUID.randomUUID().toString();

        setSizeFull();
        setPadding(true);
        setSpacing(true);

        // Header with agent indicator
        agentIndicator = new Span("Ready");
        agentIndicator.getStyle()
            .set("padding", "8px 16px")
            .set("background-color", "#e8f5e9")
            .set("border-radius", "16px")
            .set("font-size", "12px")
            .set("color", "#2e7d32");

        HorizontalLayout header = new HorizontalLayout();
        header.setWidthFull();
        header.setJustifyContentMode(JustifyContentMode.END);
        header.add(agentIndicator);

        messageList = new MessageList();
        messageList.setSizeFull();

        messageInput = new MessageInput();
        messageInput.setWidthFull();
        messageInput.addSubmitListener(event -> handleUserMessage(event.getValue()));

        add(header, messageList, messageInput);
        setFlexGrow(0, header);
        setFlexGrow(1, messageList);
        setFlexGrow(0, messageInput);

        addWelcomeMessage();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
    }

    @Override
    protected void onDetach(com.vaadin.flow.component.DetachEvent detachEvent) {
        super.onDetach(detachEvent);
        if (streamSubscription != null && !streamSubscription.isDisposed()) {
            streamSubscription.dispose();
        }
    }

    private void addWelcomeMessage() {
        MessageListItem welcomeMessage = new MessageListItem(
            """
            Hello! I'm your AI Legal Assistant powered by a multi-agent system.

            I can help you with:
            • **Legal Research** - Case law, statutes, and precedents
            • **Contract Analysis** - Review and analyze agreements
            • **Document Drafting** - Create legal documents
            • **General Legal Questions** - Explanations and guidance

            How can I assist you today?
            """,
            Instant.now(),
            "Legal AI Assistant"
        );
        welcomeMessage.setUserColorIndex(1);
        messages.add(welcomeMessage);
        messageList.setItems(messages);
    }

    private void handleUserMessage(String userMessage) {
        if (userMessage == null || userMessage.trim().isEmpty()) {
            return;
        }

        log.info("Handling user message: [{}]", userMessage);
        messageInput.setEnabled(false);

        // Add user message
        MessageListItem userMessageItem = new MessageListItem(
            userMessage,
            Instant.now(),
            "You"
        );
        userMessageItem.setUserColorIndex(0);
        messages.add(userMessageItem);
        updateMessageList();

        // Update agent indicator
        updateAgentIndicator("Routing...", "#fff3e0", "#ef6c00");

        // Determine which agent will handle this
        AgentType targetAgent = orchestratorService.getRouteForQuery(userMessage);
        boolean isComplex = orchestratorService.isComplexQuery(userMessage);

        if (isComplex) {
            updateAgentIndicator("Multi-Agent Processing", "#e3f2fd", "#1565c0");
        } else {
            updateAgentIndicator(targetAgent.getDisplayName(), getAgentColor(targetAgent), getAgentTextColor(targetAgent));
        }

        startAssistantMessage(targetAgent);

        log.info("Subscribing to stream for session: {} via {}", sessionId, targetAgent);
        streamSubscription = orchestratorService.streamRequest(sessionId, userMessage)
            .subscribe(
                this::appendToAssistantMessage,
                this::handleStreamError,
                this::finishAssistantMessage
            );
        log.info("Subscription created");
    }

    private void startAssistantMessage(AgentType agentType) {
        log.info("Starting assistant message from {}", agentType.getDisplayName());
        currentAssistantMessage = new MessageListItem(
            "",
            Instant.now(),
            agentType.getDisplayName()
        );
        currentAssistantMessage.setUserColorIndex(getAgentColorIndex(agentType));
        messages.add(currentAssistantMessage);
        log.debug("Added empty assistant message to list, total messages: {}", messages.size());
        updateMessageList();
    }

    private void appendToAssistantMessage(String chunk) {
        log.debug("appendToAssistantMessage called with chunk: [{}]", chunk);

        if (chunk == null || chunk.isEmpty()) {
            return;
        }

        getUI().ifPresent(ui -> {
            log.debug("UI is present, accessing UI thread");
            ui.access(() -> {
                log.debug("Inside UI.access, appending text: [{}]", chunk);
                currentAssistantMessage.appendText(chunk);
                log.debug("Text appended successfully");
            });
        });

        if (getUI().isEmpty()) {
            log.warn("UI is NOT present!");
        }
    }

    private void handleStreamError(Throwable error) {
        log.error("Error during streaming", error);
        getUI().ifPresent(ui -> ui.access(() -> {
            currentAssistantMessage.appendText("\n\n[Error: Failed to get response from AI]");
            messageInput.setEnabled(true);
            updateAgentIndicator("Error", "#ffebee", "#c62828");
        }));
    }

    private void finishAssistantMessage() {
        log.info("Finishing assistant message");
        getUI().ifPresent(ui -> ui.access(() -> {
            log.debug("Final message list update");
            updateMessageList();
            messageInput.setEnabled(true);
            messageInput.focus();
            updateAgentIndicator("Ready", "#e8f5e9", "#2e7d32");
            log.info("Assistant message finished, input re-enabled");
        }));
    }

    private void updateMessageList() {
        messageList.setItems(new ArrayList<>(messages));
    }

    private void updateAgentIndicator(String text, String bgColor, String textColor) {
        getUI().ifPresent(ui -> ui.access(() -> {
            agentIndicator.setText(text);
            agentIndicator.getStyle()
                .set("background-color", bgColor)
                .set("color", textColor);
        }));
    }

    private int getAgentColorIndex(AgentType agentType) {
        return switch (agentType) {
            case LEGAL_RESEARCH -> 1;
            case CONTRACT_ANALYSIS -> 2;
            case DOCUMENT_DRAFTING -> 3;
            case GENERAL_LEGAL -> 4;
            case ORCHESTRATOR -> 5;
        };
    }

    private String getAgentColor(AgentType agentType) {
        return switch (agentType) {
            case LEGAL_RESEARCH -> "#e8eaf6";      // Indigo light
            case CONTRACT_ANALYSIS -> "#fce4ec";   // Pink light
            case DOCUMENT_DRAFTING -> "#e0f2f1";   // Teal light
            case GENERAL_LEGAL -> "#fff8e1";       // Amber light
            case ORCHESTRATOR -> "#e3f2fd";        // Blue light
        };
    }

    private String getAgentTextColor(AgentType agentType) {
        return switch (agentType) {
            case LEGAL_RESEARCH -> "#3949ab";      // Indigo
            case CONTRACT_ANALYSIS -> "#c2185b";   // Pink
            case DOCUMENT_DRAFTING -> "#00897b";   // Teal
            case GENERAL_LEGAL -> "#ff8f00";       // Amber
            case ORCHESTRATOR -> "#1565c0";        // Blue
        };
    }
}