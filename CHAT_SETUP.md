# Chat Interface Setup

## Overview
This application provides a streaming chat interface using Vaadin that connects to OpenAI through Spring AI, with chat history persisted in PostgreSQL.

## Components Created

### 1. Entity Layer
- **ChatMessage** (`model/ChatMessage.java`): JPA entity for storing chat messages in PostgreSQL

### 2. Repository Layer
- **ChatMessageRepository** (`repository/ChatMessageRepository.java`): Spring Data JPA repository for chat message operations

### 3. Service Layer
- **PostgresChatMemory** (`service/PostgresChatMemory.java`): Implements Spring AI's `ChatMemory` interface to persist chat history
- **AiChatService** (`service/AiChatService.java`): Service that handles streaming and non-streaming chat with OpenAI using chat memory

### 4. View Layer
- **ChatView** (`views/ChatView.java`): Vaadin chat interface with streaming support, accessible at root URL `/`

## Configuration Required

### Environment Variables
Set your OpenAI API key:
```bash
export OPENAI_API_KEY=your-api-key-here
```

### Database
The application uses Testcontainers to automatically start a PostgreSQL container with pgvector support. The database schema is auto-created by Hibernate.

## Running the Application

1. Ensure Docker is running (required for Testcontainers)
2. Set the OPENAI_API_KEY environment variable
3. Run the application:
   ```bash
   ./mvnw spring-boot:run
   ```
4. The browser will automatically open to http://localhost:8080

## Features

- **Streaming Responses**: AI responses stream in real-time for better user experience
- **Chat Memory**: Full conversation history is maintained per session in PostgreSQL
- **Session Management**: Each chat session has a unique ID for isolated conversations
- **Modern UI**: Uses Vaadin's MessageList and MessageInput components

## How It Works

1. User sends a message through the chat interface
2. The message is added to the session's chat history in PostgreSQL
3. Chat history is retrieved and sent to OpenAI along with the new message
4. OpenAI streams the response back
5. The assistant's response is saved to PostgreSQL
6. The conversation context is maintained for subsequent messages

## Database Schema

The `chat_messages` table stores:
- `id`: Primary key
- `session_id`: Groups messages by conversation
- `message_type`: USER, ASSISTANT, or SYSTEM
- `content`: The message text
- `created_at`: Timestamp
- `metadata`: Optional JSON metadata
