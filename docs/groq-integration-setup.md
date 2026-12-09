# GROQ AI Integration Setup

This document explains how to configure and use the GROQ AI-powered chatbot in BankPilot.

## Overview

The Loan360 AI assistant now uses GROQ's Chat Completions API to provide intelligent responses to user queries. The integration includes:

- **Backend**: REST API endpoint (`/api/v1/assistant/chat`) that communicates with GROQ
- **Frontend**: Angular component with real-time AI chat capabilities
- **Security**: Text redaction service to prevent sensitive data leakage

## Prerequisites

1. GROQ API key (obtain from [GROQ Console](https://console.groq.com))
2. Java 17+
3. Maven 3.8+
4. Node.js 18+ (for frontend)

## Configuration

### Backend Setup

1. **Set the GROQ API Key**

   Set the `GROQ_API_KEY` environment variable:

   **Windows (PowerShell):**
   ```powershell
   $env:GROQ_API_KEY="your-groq-api-key-here"
   ```

   **Windows (CMD):**
   ```cmd
   set GROQ_API_KEY=your-groq-api-key-here
   ```

   **Linux/Mac:**
   ```bash
   export GROQ_API_KEY="your-groq-api-key-here"
   ```

2. **Optional: Configure the Model**

   The default model is `openai/gpt-oss-20b`. To use a different model:

   ```powershell
   $env:GROQ_MODEL="llama-3.3-70b-versatile"
   ```

   Available models:
   - `openai/gpt-oss-20b` (default)
   - `llama-3.3-70b-versatile`
   - `mixtral-8x7b-32768`
   - `gemma2-9b-it`

3. **Build and Run**

   From the `backend/` directory:

   ```bash
   mvn clean install
   mvn spring-boot:run -pl bankpilot-app
   ```

   The API will be available at `http://localhost:8080/api/v1`

### Frontend Setup

1. **Install Dependencies**

   From the `frontend/` directory:

   ```bash
   npm install
   ```

2. **Run Development Server**

   ```bash
   npm start
   ```

   The application will be available at `http://localhost:4200`

## API Endpoint

### POST /api/v1/assistant/chat

**Request:**
```json
{
  "message": "What documents do I need for a home loan?",
  "history": [
    {
      "role": "user",
      "content": "Hi"
    },
    {
      "role": "assistant",
      "content": "Hello! How can I help you today?"
    }
  ]
}
```

**Response:**
```json
{
  "reply": "For a home loan, you typically need: 1. Identity proof (PAN card, Aadhaar), 2. Address proof, 3. Last 6 months salary slips, 4. Last 1 year bank statements, 5. Property documents. The exact requirements may vary.",
  "model": "openai/gpt-oss-20b"
}
```

**Error Response:**
```json
{
  "code": "AI_SERVICE_ERROR",
  "message": "AI assistant is temporarily unavailable"
}
```

## Features

### Text Redaction

The backend automatically redacts sensitive information before sending to GROQ:
- Email addresses
- PAN card numbers
- Phone numbers
- Passwords/API keys/tokens

### Rate Limiting

- Maximum message length: 2000 characters
- Maximum history: 12 messages
- Maximum completion tokens: 700

### System Prompt

The AI is configured with specific guardrails:
- Focuses on loan guidance and financial literacy
- Never asks for sensitive information
- Doesn't invent product details or make guarantees
- Redirects urgent financial distress cases to bank support

## UI Features

The chatbot interface includes:
- Floating assistant button in bottom-right corner
- Chat panel with message history
- Quick question suggestions
- Loading indicator with animated typing dots
- Error handling with fallback messages
- Mobile-responsive design

## Testing

### Manual Testing

1. Open the application at `http://localhost:4200`
2. Click "Ask Loan360 AI" button in bottom-right
3. Try asking:
   - "What documents do I need?"
   - "Am I eligible for a loan?"
   - "How do I track my application?"

### API Testing with cURL

```bash
curl -X POST http://localhost:8080/api/v1/api/v1/assistant/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "What is the loan application process?",
    "history": []
  }'
```

## Troubleshooting

### "AI assistant is temporarily unavailable"

**Cause:** GROQ API key is missing or invalid

**Solution:** 
1. Verify `GROQ_API_KEY` environment variable is set
2. Check the API key is valid at GROQ Console
3. Restart the backend application after setting the key

### "GROQ API key is not configured"

**Cause:** Environment variable not set

**Solution:** Set `GROQ_API_KEY` before starting the application

### Connection timeout

**Cause:** Network issues or GROQ API is down

**Solution:**
1. Check internet connectivity
2. Verify GROQ API status
3. Check firewall settings

## Architecture

```
┌─────────────┐         ┌──────────────┐         ┌─────────────┐
│   Angular   │         │  Spring Boot │         │   GROQ API  │
│  Component  │────────▶│  Controller  │────────▶│             │
│             │  HTTP   │              │  HTTPS  │             │
└─────────────┘         └──────────────┘         └─────────────┘
                              │
                              ▼
                        ┌──────────────┐
                        │   Redaction  │
                        │   Service    │
                        └──────────────┘
```

## Security Considerations

1. **Never commit API keys** to version control
2. **Use environment variables** for all credentials
3. **Text redaction** happens before external API calls
4. **Rate limiting** prevents abuse
5. **Error messages** don't leak internal details
6. **HTTPS required** in production

## Production Deployment

For production:

1. Use secrets management (Azure Key Vault, AWS Secrets Manager, etc.)
2. Enable HTTPS/TLS
3. Set up monitoring and alerting
4. Configure rate limiting at API gateway level
5. Use production-grade models
6. Implement request logging (without sensitive data)

## References

- [GROQ API Documentation](https://console.groq.com/docs)
- [Python Reference Implementation](../docs/python-code-for-grok.py)
- [Backend API Contracts](../docs/api/)
