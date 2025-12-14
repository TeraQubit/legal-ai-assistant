class ChatApp {
    constructor() {
        this.messagesContainer = document.getElementById('messages');
        this.messageInput = document.getElementById('message-input');
        this.sendButton = document.getElementById('send-button');
        this.agentIndicator = document.getElementById('agent-indicator');
        this.agentText = document.getElementById('agent-text');
        this.sessionId = this.generateSessionId();
        this.currentAssistantMessage = null;

        this.init();
    }

    init() {
        this.sendButton.addEventListener('click', () => this.sendMessage());
        this.messageInput.addEventListener('keypress', (e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                this.sendMessage();
            }
        });
    }

    generateSessionId() {
        return 'session-' + Date.now() + '-' + Math.random().toString(36).substr(2, 9);
    }

    async sendMessage() {
        const message = this.messageInput.value.trim();
        if (!message) return;

        this.addUserMessage(message);
        this.messageInput.value = '';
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
                throw new Error('Network response was not ok');
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder();

            while (true) {
                const { done, value } = await reader.read();
                if (done) break;

                const chunk = decoder.decode(value);
                const lines = chunk.split('\n');

                for (const line of lines) {
                    if (line.startsWith('data: ')) {
                        const data = line.substring(6);

                        if (data === '[DONE]') {
                            this.finishAssistantMessage();
                            this.updateAgentIndicator('Ready', '');
                            return;
                        }

                        if (data.startsWith('{') && data.includes('error')) {
                            try {
                                const errorData = JSON.parse(data);
                                this.addErrorMessage(errorData.error);
                                this.updateAgentIndicator('Error', 'error');
                                return;
                            } catch (e) {
                                // Not a JSON error, continue
                            }
                        }

                        if (data) {
                            this.appendToAssistantMessage(data);
                        }
                    }
                }
            }

            this.finishAssistantMessage();
            this.updateAgentIndicator('Ready', '');

        } catch (error) {
            console.error('Stream error:', error);
            this.appendToAssistantMessage('\n\n[Error: Failed to get response from AI]');
            this.finishAssistantMessage();
            this.updateAgentIndicator('Error', 'error');
        }
    }

    addUserMessage(text) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message user';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content';
        contentDiv.innerHTML = `<strong>You</strong><p>${this.escapeHtml(text)}</p>`;

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);
        this.scrollToBottom();
    }

    startAssistantMessage() {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message assistant';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content';
        contentDiv.innerHTML = '<strong>Legal AI Assistant</strong><p></p>';

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);

        this.currentAssistantMessage = contentDiv.querySelector('p');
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
            this.currentAssistantMessage.innerHTML = this.formatMarkdown(text);
            this.currentAssistantMessage = null;
            this.scrollToBottom();
        }
    }

    addErrorMessage(error) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'message assistant';

        const contentDiv = document.createElement('div');
        contentDiv.className = 'message-content error-message';
        contentDiv.innerHTML = `<strong>Error</strong><p>${this.escapeHtml(error)}</p>`;

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);
        this.scrollToBottom();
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

    formatMarkdown(text) {
        let html = this.escapeHtml(text);

        html = html.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>');
        html = html.replace(/\*(.*?)\*/g, '<em>$1</em>');
        html = html.replace(/\n\n/g, '</p><p>');
        html = html.replace(/\n/g, '<br>');

        const lines = html.split('</p><p>');
        html = lines.map(line => {
            if (line.trim().startsWith('- ') || line.trim().startsWith('• ')) {
                const items = line.split(/<br>/);
                const listItems = items
                    .filter(item => item.trim().startsWith('- ') || item.trim().startsWith('• '))
                    .map(item => '<li>' + item.replace(/^[•\-]\s*/, '') + '</li>')
                    .join('');
                if (listItems) {
                    return '<ul>' + listItems + '</ul>';
                }
            }
            return '<p>' + line + '</p>';
        }).join('');

        html = html.replace(/<p><\/p>/g, '');

        return html;
    }
}

document.addEventListener('DOMContentLoaded', () => {
    new ChatApp();
});