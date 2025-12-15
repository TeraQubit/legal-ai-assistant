class ChatApp {
    constructor() {
        this.messagesContainer = document.getElementById('messages');
        this.messageInput = document.getElementById('message-input');
        this.sendButton = document.getElementById('send-button');
        this.clearChatButton = document.getElementById('clear-chat-button');
        this.agentIndicator = document.getElementById('agent-indicator');
        this.agentText = document.getElementById('agent-text');
        this.charCount = document.getElementById('char-count');
        this.sessionId = this.getOrCreateSessionId();
        this.currentAssistantMessage = null;

        // Configure marked.js for markdown rendering
        if (typeof marked !== 'undefined') {
            marked.setOptions({
                breaks: true,
                gfm: true,
                headerIds: false,
                mangle: false
            });
        }

        this.init();
        this.loadConversationHistory();
    }

    init() {
        // Send message on button click
        this.sendButton.addEventListener('click', () => this.sendMessage());

        // Send message on Enter (but not Shift+Enter)
        this.messageInput.addEventListener('keypress', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                this.sendMessage();
            }
        });

        // Update character counter
        this.messageInput.addEventListener('input', () => {
            this.updateCharCounter();
        });

        // Clear chat
        this.clearChatButton.addEventListener('click', () => {
            this.clearConversation();
        });

        // Auto-resize textarea
        this.messageInput.addEventListener('input', () => {
            this.autoResizeTextarea();
        });

        this.updateCharCounter();
    }

    getOrCreateSessionId() {
        let sessionId = sessionStorage.getItem('legal-ai-session-id');
        if (!sessionId) {
            sessionId = 'session-' + Date.now() + '-' + Math.random().toString(36).substr(2, 9);
            sessionStorage.setItem('legal-ai-session-id', sessionId);
        }
        return sessionId;
    }

    loadConversationHistory() {
        const history = localStorage.getItem('legal-ai-conversation-' + this.sessionId);
        if (history) {
            try {
                const messages = JSON.parse(history);
                // Clear welcome message first
                this.messagesContainer.innerHTML = '';
                messages.forEach(msg => {
                    if (msg.type === 'user') {
                        this.addUserMessage(msg.content, msg.timestamp);
                    } else {
                        this.addAssistantMessage(msg.content, msg.timestamp);
                    }
                });
            } catch (e) {
                console.error('Failed to load conversation history:', e);
            }
        }
    }

    saveConversationHistory() {
        const messages = [];
        this.messagesContainer.querySelectorAll('.message').forEach(msg => {
            const isUser = msg.classList.contains('user');
            const content = msg.querySelector('.message-body')?.textContent?.trim();
            const timestamp = msg.querySelector('.timestamp')?.textContent;
            if (content) {
                messages.push({
                    type: isUser ? 'user' : 'assistant',
                    content: content,
                    timestamp: timestamp
                });
            }
        });
        localStorage.setItem('legal-ai-conversation-' + this.sessionId, JSON.stringify(messages));
    }

    clearConversation() {
        if (confirm('Are you sure you want to clear the conversation? This cannot be undone.')) {
            localStorage.removeItem('legal-ai-conversation-' + this.sessionId);
            sessionStorage.removeItem('legal-ai-session-id');
            location.reload();
        }
    }

    updateCharCounter() {
        const count = this.messageInput.value.length;
        this.charCount.textContent = count;

        const counter = this.charCount.parentElement;
        counter.classList.remove('warning', 'danger');

        if (count > 3500) {
            counter.classList.add('danger');
        } else if (count > 3000) {
            counter.classList.add('warning');
        }
    }

    autoResizeTextarea() {
        this.messageInput.style.height = 'auto';
        this.messageInput.style.height = Math.min(this.messageInput.scrollHeight, 200) + 'px';
    }

    formatTimestamp(date = new Date()) {
        const hours = date.getHours().toString().padStart(2, '0');
        const minutes = date.getMinutes().toString().padStart(2, '0');
        return `${hours}:${minutes}`;
    }

    async sendMessage() {
        const message = this.messageInput.value.trim();
        if (!message) return;

        this.addUserMessage(message);
        this.messageInput.value = '';
        this.updateCharCounter();
        this.autoResizeTextarea();
        this.setInputEnabled(false);
        this.updateAgentIndicator('Routing...', 'routing');

        try {
            await this.streamResponse(message);
        } catch (error) {
            console.error('Error sending message:', error);
            this.addErrorMessage('Failed to send message. Please try again.');
            this.updateAgentIndicator('Error', 'error');
        } finally {
            this.setInputEnabled(true);
            this.messageInput.focus();
            this.saveConversationHistory();
        }
    }

    async streamResponse(message) {
        this.updateAgentIndicator('Processing...', 'processing');
        this.startAssistantMessage();

        try {
            const response = await fetch('/api/chat/stream', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    message: message,
                    sessionId: this.sessionId
                })
            });

            if (!response.ok) {
                throw new Error(`HTTP ${response.status}: ${response.statusText}`);
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder();
            let buffer = '';

            while (true) {
                const { done, value } = await reader.read();
                if (done) break;

                buffer += decoder.decode(value, { stream: true });
                const lines = buffer.split('\n');
                buffer = lines.pop() || '';

                for (const line of lines) {
                    if (line.startsWith('data:')) {
                        // SSE spec: "data:" followed by content
                        // Spring WebFlux does NOT add a space after "data:"
                        // So all content after "data:" is actual data (including leading spaces)
                        let data = line.substring(5);  // Skip "data:"

                        // Debug: log raw SSE line and extracted data
                        console.log('[SSE Debug] Raw line:', JSON.stringify(line));
                        console.log('[SSE Debug] Extracted data:', JSON.stringify(data));

                        // Handle [DONE] marker (may have optional space before it)
                        if (data === '[DONE]' || data === ' [DONE]') {
                            console.log('[SSE Debug] Received DONE marker');
                            this.finishAssistantMessage();
                            this.updateAgentIndicator('Ready', '');
                            return;
                        }

                        if (data.startsWith('{')) {
                            try {
                                const errorData = JSON.parse(data);
                                if (errorData.error) {
                                    this.addErrorMessage(errorData.error);
                                    this.updateAgentIndicator('Error', 'error');
                                    return;
                                }
                            } catch (e) {
                                // Not JSON, treat as text
                            }
                        }

                        // Always append, even if it's just a space or empty
                        console.log('[SSE Debug] Appending to message:', JSON.stringify(data));
                        this.appendToAssistantMessage(data);
                    }
                }
            }

            this.finishAssistantMessage();
            this.updateAgentIndicator('Ready', '');

        } catch (error) {
            console.error('Stream error:', error);
            this.appendToAssistantMessage('\n\n[Error: Failed to get response from AI. Please try again.]');
            this.finishAssistantMessage();
            this.updateAgentIndicator('Error', 'error');
        }
    }

    addUserMessage(text, timestamp = null) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message user';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content';

        const time = timestamp || this.formatTimestamp();

        contentDiv.innerHTML = `
            <div class="message-header">
                <strong>You</strong>
                <span class="timestamp">${time}</span>
            </div>
            <div class="message-body">${this.escapeHtml(text)}</div>
        `;

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);
        this.scrollToBottom();
    }

    startAssistantMessage() {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message assistant';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content';

        contentDiv.innerHTML = `
            <div class="message-header">
                <strong>Legal AI Assistant</strong>
                <span class="timestamp">${this.formatTimestamp()}</span>
            </div>
            <div class="message-body"></div>
        `;

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);

        this.currentAssistantMessage = contentDiv.querySelector('.message-body');
        this.scrollToBottom();
    }

    appendToAssistantMessage(text) {
        if (this.currentAssistantMessage) {
            const currentText = this.currentAssistantMessage.textContent;
            this.currentAssistantMessage.textContent = currentText + text;
            this.scrollToBottom();
        }
    }

    finishAssistantMessage() {
        if (this.currentAssistantMessage) {
            const text = this.currentAssistantMessage.textContent;
            const html = this.renderMarkdown(text);
            this.currentAssistantMessage.innerHTML = html;

            // Add copy button
            const copyButton = this.createCopyButton(text);
            this.currentAssistantMessage.parentElement.appendChild(copyButton);

            // Highlight code blocks
            if (typeof hljs !== 'undefined') {
                this.currentAssistantMessage.querySelectorAll('pre code').forEach((block) => {
                    hljs.highlightElement(block);
                });
            }

            this.currentAssistantMessage = null;
            this.scrollToBottom();
        }
    }

    addAssistantMessage(text, timestamp = null) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message assistant';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content';

        const time = timestamp || this.formatTimestamp();
        const html = this.renderMarkdown(text);

        contentDiv.innerHTML = `
            <div class="message-header">
                <strong>Legal AI Assistant</strong>
                <span class="timestamp">${time}</span>
            </div>
            <div class="message-body">${html}</div>
        `;

        const copyButton = this.createCopyButton(text);
        contentDiv.appendChild(copyButton);

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);

        // Highlight code blocks
        if (typeof hljs !== 'undefined') {
            contentDiv.querySelectorAll('pre code').forEach((block) => {
                hljs.highlightElement(block);
            });
        }

        this.scrollToBottom();
    }

    addErrorMessage(error) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message assistant';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content error-message';
        contentDiv.innerHTML = `
            <div class="message-header">
                <strong>Error</strong>
                <span class="timestamp">${this.formatTimestamp()}</span>
            </div>
            <div class="message-body">${this.escapeHtml(error)}</div>
        `;

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);
        this.scrollToBottom();
    }

    createCopyButton(text) {
        const button = document.createElement('button');
        button.className = 'copy-button';
        button.textContent = 'Copy';
        button.addEventListener('click', async () => {
            try {
                await navigator.clipboard.writeText(text);
                button.textContent = 'Copied!';
                button.classList.add('copied');
                setTimeout(() => {
                    button.textContent = 'Copy';
                    button.classList.remove('copied');
                }, 2000);
            } catch (err) {
                console.error('Failed to copy:', err);
                button.textContent = 'Failed';
                setTimeout(() => {
                    button.textContent = 'Copy';
                }, 2000);
            }
        });
        return button;
    }

    renderMarkdown(text) {
        if (typeof marked !== 'undefined') {
            try {
                return marked.parse(text);
            } catch (e) {
                console.error('Markdown parsing error:', e);
                return this.escapeHtml(text).replace(/\n/g, '<br>');
            }
        }

        // Fallback simple formatting
        return this.simpleFormat(text);
    }

    simpleFormat(text) {
        let html = this.escapeHtml(text);

        // Bold
        html = html.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>');
        html = html.replace(/\*(.*?)\*/g, '<em>$1</em>');

        // Code blocks
        html = html.replace(/```([\s\S]*?)```/g, '<pre><code>$1</code></pre>');
        html = html.replace(/`(.*?)`/g, '<code>$1</code>');

        // Paragraphs and line breaks
        html = html.replace(/\n\n/g, '</p><p>');
        html = html.replace(/\n/g, '<br>');

        // Lists
        const lines = html.split('</p><p>');
        html = lines.map(line => {
            if (line.includes('- ') || line.includes('• ')) {
                const items = line.split(/<br>/)
                    .filter(item => item.trim().startsWith('- ') || item.trim().startsWith('• '))
                    .map(item => '<li>' + item.replace(/^[•\-]\s*/, '') + '</li>')
                    .join('');
                if (items) {
                    return '<ul>' + items + '</ul>';
                }
            }
            return '<p>' + line + '</p>';
        }).join('');

        html = html.replace(/<p><\/p>/g, '');

        return html;
    }

    updateAgentIndicator(text, className) {
        this.agentText.textContent = text;
        this.agentIndicator.className = 'agent-indicator';
        if (className) {
            this.agentIndicator.classList.add(className);
        }
    }

    setInputEnabled(enabled) {
        this.messageInput.disabled = !enabled;
        this.sendButton.disabled = !enabled;
    }

    scrollToBottom() {
        this.messagesContainer.scrollTop = this.messagesContainer.scrollHeight;
    }

    escapeHtml(text) {
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }
}

// Initialize app when DOM is ready
document.addEventListener('DOMContentLoaded', () => {
    new ChatApp();
});
