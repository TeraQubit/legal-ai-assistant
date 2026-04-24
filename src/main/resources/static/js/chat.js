class ChatApp {
    constructor() {
        this.messagesContainer = document.getElementById('messages');
        this.messageInput = document.getElementById('message-input');
        this.sendButton = document.getElementById('send-button');
        this.clearChatButton = document.getElementById('clear-chat-button');
        this.agentIndicator = document.getElementById('agent-indicator');
        this.agentText = document.getElementById('agent-text');
        this.userDisplay = document.getElementById('user-display');
        this.charCount = document.getElementById('char-count');
        this.sessionId = this.getOrCreateSessionId();
        this.currentAssistantMessage = null;
        this.renderState = null;

        // File upload elements
        this.fileInput = document.getElementById('file-input');
        this.attachButton = document.getElementById('attach-button');
        this.uploadedFilesContainer = document.getElementById('uploaded-files');
        this.inputContainer = document.getElementById('input-container');
        this.dragOverlay = document.getElementById('drag-overlay');
        this.uploadedDocuments = new Map(); // documentId -> {fileName, status}

        // Bilingual state
        this.outputLanguage = localStorage.getItem('outputLanguage') || 'EN';

        // T003: Configure DOMPurify with explicit allowlist
        this.DOMPURIFY_CONFIG = {
            ALLOWED_TAGS: [
                'p', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
                'ul', 'ol', 'li',
                'table', 'thead', 'tbody', 'tr', 'th', 'td',
                'blockquote', 'pre', 'code',
                'em', 'strong', 'a', 'hr', 'br', 'img',
                'span', 'div', 'del', 'sup', 'sub',
                'input', // for GFM task list checkboxes
                'dl', 'dt', 'dd', // definition lists
                'bdi' // bidirectional isolation for bilingual content
            ],
            ALLOWED_ATTR: [
                'href', 'src', 'alt', 'title', 'class', 'id', 'target',
                'rel', 'type', 'checked', 'disabled', 'dir'
            ],
            FORBID_TAGS: ['script', 'iframe', 'object', 'embed', 'form', 'style', 'textarea', 'select', 'button'],
            FORBID_ATTR: [
                'onerror', 'onload', 'onclick', 'onmouseover', 'onmouseout',
                'onmouseenter', 'onmouseleave', 'onfocus', 'onblur', 'onsubmit',
                'onkeydown', 'onkeyup', 'onkeypress', 'onchange', 'oninput'
            ],
            ALLOW_DATA_ATTR: false
        };

        // T004: Configure marked.js with custom renderer
        if (typeof marked !== 'undefined') {
            const renderer = new marked.Renderer();

            // Add target="_blank" and rel="noopener noreferrer" to all links
            renderer.link = function(href, title, text) {
                // Handle marked.js v11+ object-based arguments
                if (typeof href === 'object') {
                    const token = href;
                    href = token.href;
                    title = token.title;
                    text = token.text;
                }
                const titleAttr = title ? ` title="${title}"` : '';
                return `<a href="${href}" target="_blank" rel="noopener noreferrer"${titleAttr}>${text}</a>`;
            };

            // Ensure fenced code blocks output language class on <code> elements
            renderer.code = function(code, language, escaped) {
                // Handle marked.js v11+ object-based arguments
                if (typeof code === 'object') {
                    const token = code;
                    code = token.text;
                    language = token.lang;
                    escaped = token.escaped;
                }
                const lang = language || '';
                const langClass = lang ? ` class="language-${lang}"` : '';
                const escapedCode = code.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
                return `<pre><code${langClass}>${escapedCode}</code></pre>`;
            };

            marked.setOptions({
                breaks: true,
                gfm: true,
                headerIds: false,
                mangle: false
            });
            marked.use({ renderer });
        }

        this.init();
        this.checkSessionStatus();
        this.loadUserInfo();
        this.initFileUpload();
        this.initLanguageToggle();
        this.loadConversationHistory();
        this.loadSessionDocuments();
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

    initFileUpload() {
        // Attach button click
        this.attachButton.addEventListener('click', () => {
            this.fileInput.click();
        });

        // File input change
        this.fileInput.addEventListener('change', (e) => {
            this.handleFileSelect(e.target.files);
            this.fileInput.value = ''; // Reset to allow re-selecting same file
        });

        // Drag and drop
        this.inputContainer.addEventListener('dragover', (e) => {
            e.preventDefault();
            e.stopPropagation();
            this.dragOverlay.classList.add('active');
        });

        this.inputContainer.addEventListener('dragleave', (e) => {
            e.preventDefault();
            e.stopPropagation();
            if (!this.inputContainer.contains(e.relatedTarget)) {
                this.dragOverlay.classList.remove('active');
            }
        });

        this.inputContainer.addEventListener('drop', (e) => {
            e.preventDefault();
            e.stopPropagation();
            this.dragOverlay.classList.remove('active');
            this.handleFileSelect(e.dataTransfer.files);
        });
    }

    initLanguageToggle() {
        // Create language toggle in the chat header
        const chatHeader = document.querySelector('.chat-header');
        if (!chatHeader) return;

        const toggle = document.createElement('div');
        toggle.className = 'language-toggle';
        toggle.innerHTML = `
            <span class="lang-option ${this.outputLanguage === 'EN' ? 'active' : ''}" data-lang="EN">EN</span>
            <span class="lang-option ${this.outputLanguage === 'AR' ? 'active' : ''}" data-lang="AR">AR</span>
        `;
        chatHeader.appendChild(toggle);

        toggle.addEventListener('click', (e) => {
            const langOption = e.target.closest('.lang-option');
            if (!langOption) return;
            const lang = langOption.dataset.lang;
            if (lang === this.outputLanguage) return;

            this.outputLanguage = lang;
            localStorage.setItem('outputLanguage', lang);

            toggle.querySelectorAll('.lang-option').forEach(opt => opt.classList.remove('active'));
            langOption.classList.add('active');

            // Toggle RTL on the messages container for new messages
            if (lang === 'AR') {
                this.messagesContainer.classList.add('rtl');
            } else {
                this.messagesContainer.classList.remove('rtl');
            }
        });

        // Apply initial RTL state
        if (this.outputLanguage === 'AR') {
            this.messagesContainer.classList.add('rtl');
        }
    }

    handleUnauthorized(response) {
        if (response && response.status === 401) {
            window.location.href = '/login';
            return true;
        }
        return false;
    }

    async checkSessionStatus() {
        try {
            const response = await fetch('/api/auth/status');
            if (this.handleUnauthorized(response)) {
                return;
            }
            if (!response.ok) {
                return;
            }
            const status = await response.json();
            if (!status.authenticated) {
                window.location.href = '/login';
            }
        } catch (error) {
            console.warn('Failed to check session status:', error);
        }
    }

    async loadUserInfo() {
        if (!this.userDisplay) {
            return;
        }

        try {
            const response = await fetch('/api/auth/me');
            if (this.handleUnauthorized(response)) {
                return;
            }
            if (!response.ok) {
                return;
            }
            const userInfo = await response.json();
            if (userInfo && userInfo.username) {
                this.userDisplay.textContent = `Signed in as ${userInfo.username}`;
            }
        } catch (error) {
            console.warn('Failed to load user info:', error);
        }
    }

    async handleFileSelect(files) {
        for (const file of files) {
            // Validate file type
            const validTypes = ['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', 'application/msword', 'text/plain'];
            if (!validTypes.includes(file.type) && !file.name.match(/\.(pdf|docx?|txt)$/i)) {
                this.showFileError(file.name, 'Unsupported file type. Please upload PDF, DOCX, or TXT files.');
                continue;
            }

            // Validate file size (25MB)
            if (file.size > 25 * 1024 * 1024) {
                this.showFileError(file.name, 'File too large. Maximum size is 25MB.');
                continue;
            }

            await this.uploadFile(file);
        }
    }

    async uploadFile(file) {
        const tempId = 'temp-' + Date.now();
        this.addFilePreview(tempId, file.name, 'uploading');

        try {
            const formData = new FormData();
            formData.append('file', file);
            formData.append('sessionId', this.sessionId);

            const response = await fetch('/api/session/documents/upload', {
                method: 'POST',
                body: formData
            });

            if (this.handleUnauthorized(response)) {
                return;
            }

            const result = await response.json();

            // Remove temp preview
            this.removeFilePreview(tempId);

            if (response.ok && result.status !== 'FAILED') {
                this.uploadedDocuments.set(result.documentId, {
                    fileName: result.fileName,
                    status: result.status,
                    classification: result.classification || null,
                    ocrConfidence: result.ocrConfidence || null
                });
                this.addFilePreview(result.documentId, result.fileName, 'completed', result.classification, result.ocrConfidence);
                this.showUploadSuccess(result.fileName);
            } else {
                this.showFileError(file.name, result.message || 'Upload failed');
            }
        } catch (error) {
            this.removeFilePreview(tempId);
            this.showFileError(file.name, 'Upload failed: ' + error.message);
        }
    }

    addFilePreview(documentId, fileName, status, classification, ocrConfidence) {
        const preview = document.createElement('div');
        preview.className = 'file-preview-item ' + status;
        preview.dataset.documentId = documentId;

        let classificationHtml = '';
        if (classification && status === 'completed') {
            const lang = classification.detectedLanguage || '';
            const type = classification.detectedType || 'OTHER';
            const conf = classification.confidence != null ? Math.round(classification.confidence * 100) + '%' : '';
            classificationHtml = `
                <span class="classification-pill">
                    ${lang ? `<span class="lang-badge">${this.escapeHtml(lang)}</span>` : ''}
                    <span class="type-label">${this.escapeHtml(type)}</span>
                    ${conf ? `<span class="conf-label">${conf}</span>` : ''}
                </span>
                <select class="type-override-select" title="Change document type">
                    <option value="" disabled selected>Change type</option>
                    <option value="INVESTMENT">Investment</option>
                    <option value="CONTRACT">Contract</option>
                    <option value="NDA">NDA</option>
                    <option value="OTHER">Other</option>
                </select>
            `;
        }

        let ocrWarningHtml = '';
        if (ocrConfidence != null && ocrConfidence < 0.75 && status === 'completed') {
            ocrWarningHtml = `<span class="banner-unsupported-type" style="font-size:0.75em;margin-left:4px">⚠ Low OCR quality</span>`;
        }
        preview.innerHTML = `
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
            </svg>
            <span class="file-name">${this.escapeHtml(fileName)}</span>
            ${classificationHtml}
            ${ocrWarningHtml}
            ${status === 'uploading' ? '<span class="upload-spinner"></span>' : ''}
            ${status === 'completed' ? `
                <button class="doc-action-btn summary-btn" title="Generate Summary">Summary</button>
                <button class="doc-action-btn risks-btn" title="Analyze Risks">Risks</button>
                <button class="remove-file" title="Remove file">&times;</button>
            ` : ''}
        `;

        if (status === 'completed') {
            const removeBtn = preview.querySelector('.remove-file');
            removeBtn.addEventListener('click', () => this.removeDocument(documentId));

            const summaryBtn = preview.querySelector('.summary-btn');
            summaryBtn.addEventListener('click', () => this.requestDocumentSummary(documentId));

            const risksBtn = preview.querySelector('.risks-btn');
            risksBtn.addEventListener('click', () => this.requestDocumentRisks(documentId));

            const typeSelect = preview.querySelector('.type-override-select');
            if (typeSelect) {
                typeSelect.addEventListener('change', (e) => this.overrideDocumentType(documentId, e.target.value, preview));
            }
        }

        this.uploadedFilesContainer.appendChild(preview);
    }

    removeFilePreview(documentId) {
        const preview = this.uploadedFilesContainer.querySelector(`[data-document-id="${documentId}"]`);
        if (preview) {
            preview.remove();
        }
    }

    async removeDocument(documentId) {
        try {
            const response = await fetch(`/api/session/documents/${this.sessionId}/${documentId}`, {
                method: 'DELETE'
            });
            if (this.handleUnauthorized(response)) {
                return;
            }
            this.removeFilePreview(documentId);
            this.uploadedDocuments.delete(documentId);
        } catch (error) {
            console.error('Failed to remove document:', error);
        }
    }

    async loadSessionDocuments() {
        try {
            const response = await fetch(`/api/session/documents/${this.sessionId}`);
            if (this.handleUnauthorized(response)) {
                return;
            }
            if (response.ok) {
                const documents = await response.json();
                documents.forEach(doc => {
                    this.uploadedDocuments.set(doc.documentId, {
                        fileName: doc.fileName,
                        status: doc.status
                    });
                    if (doc.status === 'COMPLETED') {
                        this.addFilePreview(doc.documentId, doc.fileName, 'completed');
                    }
                });
            }
        } catch (error) {
            console.error('Failed to load session documents:', error);
        }
    }

    showFileError(fileName, message) {
        const errorDiv = document.createElement('div');
        errorDiv.className = 'file-error';
        errorDiv.innerHTML = `
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="15" y1="9" x2="9" y2="15"></line>
                <line x1="9" y1="9" x2="15" y2="15"></line>
            </svg>
            <span>${this.escapeHtml(fileName)}: ${this.escapeHtml(message)}</span>
        `;
        this.uploadedFilesContainer.appendChild(errorDiv);
        setTimeout(() => errorDiv.remove(), 5000);
    }

    showUploadSuccess(fileName) {
        this.updateAgentIndicator(`Uploaded: ${fileName}`, 'success');
        setTimeout(() => this.updateAgentIndicator('Ready', ''), 3000);
    }

    async requestDocumentSummary(documentId) {
        this.updateAgentIndicator('Generating summary...', '');
        try {
            const response = await fetch(
                `/api/session/documents/${encodeURIComponent(documentId)}/summary?sessionId=${encodeURIComponent(this.sessionId)}&outputLanguage=${this.outputLanguage}`,
                { method: 'POST' }
            );
            if (this.handleUnauthorized(response)) return;
            if (response.status === 404) {
                this.addAssistantMessage('Document not found.');
                return;
            }
            if (response.status === 409) {
                this.addAssistantMessage('Document is still being processed. Please wait and try again.');
                return;
            }
            const result = await response.json();
            let content = '';
            if (result.bannerMessage) {
                content += `<div class="banner-unsupported-type">${this.escapeHtml(result.bannerMessage)}</div>\n\n`;
            }
            content += result.markdown || 'Summary generated successfully.';
            this.addAssistantMessage(content);
        } catch (error) {
            this.addAssistantMessage('Failed to generate summary: ' + error.message);
        } finally {
            this.updateAgentIndicator('Ready', '');
        }
    }

    async requestDocumentRisks(documentId) {
        this.updateAgentIndicator('Analyzing risks...', '');
        try {
            const response = await fetch(
                `/api/session/documents/${encodeURIComponent(documentId)}/risks?sessionId=${encodeURIComponent(this.sessionId)}&outputLanguage=${this.outputLanguage}`,
                { method: 'POST' }
            );
            if (this.handleUnauthorized(response)) return;
            if (response.status === 404) {
                this.addAssistantMessage('Document not found.');
                return;
            }
            if (response.status === 409) {
                this.addAssistantMessage('Document is still being processed. Please wait and try again.');
                return;
            }
            const result = await response.json();
            let content = '';
            if (result.bannerMessage) {
                content += `<div class="banner-unsupported-type">${this.escapeHtml(result.bannerMessage)}</div>\n\n`;
            }
            content += result.markdown || 'Risk report generated successfully.';
            this.addAssistantMessage(content);
        } catch (error) {
            this.addAssistantMessage('Failed to generate risk report: ' + error.message);
        } finally {
            this.updateAgentIndicator('Ready', '');
        }
    }

    async overrideDocumentType(documentId, newType, previewElement) {
        try {
            const response = await fetch(
                `/api/session/documents/${encodeURIComponent(documentId)}/classification?sessionId=${encodeURIComponent(this.sessionId)}`,
                {
                    method: 'PATCH',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ overrideType: newType })
                }
            );
            if (this.handleUnauthorized(response)) return;
            if (response.ok) {
                const result = await response.json();
                const typeLabel = previewElement.querySelector('.type-label');
                if (typeLabel) typeLabel.textContent = newType;
                this.updateAgentIndicator(`Type changed to ${newType}`, 'success');
                setTimeout(() => this.updateAgentIndicator('Ready', ''), 2000);
            }
        } catch (error) {
            this.updateAgentIndicator('Failed to update type', 'error');
        }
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
                // Keep the server-rendered welcome message, append conversation after it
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
        const allMessages = this.messagesContainer.querySelectorAll('.message');
        // Skip the first message (server-rendered welcome) so it always comes from chat.html
        allMessages.forEach((msg, index) => {
            if (index === 0) return;
            const isUser = msg.classList.contains('user');
            const messageBody = msg.querySelector('.message-body');
            const content = isUser
                ? messageBody?.textContent?.trim()
                : (messageBody?.dataset?.raw || messageBody?.textContent?.trim());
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
                    sessionId: this.sessionId,
                    outputLanguage: this.outputLanguage
                })
            });

            if (this.handleUnauthorized(response)) {
                return;
            }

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
                        let data = line.substring(5);

                        // Handle [DONE] marker (may have optional space before it)
                        if (data === '[DONE]' || data === ' [DONE]') {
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

                        // Decode Unicode Line Separator back to newline.
                        // The backend encodes \n as \u2028 to prevent SSE
                        // protocol newlines from breaking the data field.
                        data = data.replaceAll('\u2028', '\n');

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
        this.renderState = {
            accumulatedText: '',
            lastRenderLength: 0,
            renderTimer: null,
            isUserScrolled: false
        };
        this.scrollToBottom();
    }

    appendToAssistantMessage(text) {
        if (this.currentAssistantMessage) {
            if (!this.renderState) {
                this.renderState = {
                    accumulatedText: '',
                    lastRenderLength: 0,
                    renderTimer: null,
                    isUserScrolled: false
                };
            }

            this.renderState.accumulatedText += text;

            if (this.renderState.renderTimer) {
                clearTimeout(this.renderState.renderTimer);
            }

            this.renderState.renderTimer = setTimeout(() => {
                if (!this.currentAssistantMessage) {
                    return;
                }
                const shouldScroll = this.shouldAutoScroll();

                // T010: Handle unclosed code fences during streaming
                let textToRender = this.renderState.accumulatedText;
                const fenceMatches = textToRender.match(/```/g);
                if (fenceMatches && fenceMatches.length % 2 !== 0) {
                    // Odd number of triple backticks — append a closing fence
                    textToRender = textToRender + '\n```';
                }

                const html = this.renderMarkdown(textToRender);
                this.currentAssistantMessage.innerHTML = html;
                this.renderState.lastRenderLength = this.renderState.accumulatedText.length;
                this.smartScroll(shouldScroll);
            }, 100);
        }
    }

    finishAssistantMessage() {
        if (this.currentAssistantMessage) {
            if (this.renderState?.renderTimer) {
                clearTimeout(this.renderState.renderTimer);
            }

            const shouldScroll = this.shouldAutoScroll();
            const text = this.renderState?.accumulatedText || this.currentAssistantMessage.textContent || '';
            const html = this.renderMarkdown(text);
            this.currentAssistantMessage.innerHTML = html;
            this.currentAssistantMessage.dataset.raw = text;

            // Add copy button
            const copyButton = this.createCopyButton(this.currentAssistantMessage);
            this.currentAssistantMessage.parentElement.appendChild(copyButton);

            // Highlight code blocks
            if (typeof hljs !== 'undefined') {
                this.currentAssistantMessage.querySelectorAll('pre code').forEach((block) => {
                    hljs.highlightElement(block);
                });
            }

            this.addCodeCopyButtons(this.currentAssistantMessage);

            this.currentAssistantMessage = null;
            this.renderState = null;
            this.smartScroll(shouldScroll);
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

        const messageBody = contentDiv.querySelector('.message-body');
        if (messageBody) {
            messageBody.dataset.raw = text;
        }

        const copyButton = this.createCopyButton(messageBody);
        contentDiv.appendChild(copyButton);

        messageDiv.appendChild(contentDiv);
        this.messagesContainer.appendChild(messageDiv);

        // Highlight code blocks
        if (typeof hljs !== 'undefined') {
            contentDiv.querySelectorAll('pre code').forEach((block) => {
                hljs.highlightElement(block);
            });
        }

        this.addCodeCopyButtons(messageBody);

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

    createCopyButton(messageBody) {
        const button = document.createElement('button');
        button.className = 'copy-button';
        button.textContent = 'Copy';
        button.addEventListener('click', async () => {
            try {
                const rawMarkdown = messageBody?.dataset?.raw || messageBody?.textContent?.trim() || '';
                const renderedHtml = messageBody?.innerHTML || '';
                await this.copyToClipboard(rawMarkdown, renderedHtml);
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

    async copyToClipboard(rawMarkdown, renderedHtml) {
        try {
            const htmlBlob = new Blob([renderedHtml], { type: 'text/html' });
            const textBlob = new Blob([rawMarkdown], { type: 'text/plain' });
            const item = new ClipboardItem({
                'text/html': htmlBlob,
                'text/plain': textBlob
            });
            await navigator.clipboard.write([item]);
        } catch (err) {
            await navigator.clipboard.writeText(rawMarkdown);
        }
    }

    renderMarkdown(text) {
        if (typeof marked !== 'undefined') {
            try {
                const rawHtml = marked.parse(text);
                if (typeof DOMPurify !== 'undefined') {
                    return DOMPurify.sanitize(rawHtml, this.DOMPURIFY_CONFIG);
                }
                return rawHtml;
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

    addCodeCopyButtons(messageBody) {
        if (!messageBody) {
            return;
        }

        messageBody.querySelectorAll('pre').forEach((preBlock) => {
            if (preBlock.querySelector('.code-copy-button')) {
                return;
            }

            const codeContent = preBlock.querySelector('code')?.textContent || preBlock.textContent || '';
            const copyBtn = document.createElement('button');
            copyBtn.className = 'code-copy-button';
            copyBtn.textContent = 'Copy';
            copyBtn.addEventListener('click', async () => {
                try {
                    await navigator.clipboard.writeText(codeContent);
                    copyBtn.textContent = 'Copied!';
                    setTimeout(() => {
                        copyBtn.textContent = 'Copy';
                    }, 2000);
                } catch (err) {
                    copyBtn.textContent = 'Failed';
                    setTimeout(() => {
                        copyBtn.textContent = 'Copy';
                    }, 2000);
                }
            });
            preBlock.appendChild(copyBtn);
        });
    }

    shouldAutoScroll() {
        const container = this.messagesContainer;
        const threshold = 100;
        return container.scrollHeight - container.scrollTop - container.clientHeight < threshold;
    }

    smartScroll(shouldScroll) {
        if (shouldScroll) {
            this.messagesContainer.scrollTop = this.messagesContainer.scrollHeight;
        }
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
