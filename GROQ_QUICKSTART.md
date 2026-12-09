# GROQ AI Chatbot - Quick Start Guide

## Prerequisites

- Java 17+
- Maven 3.8+
- Node.js 18+
- GROQ API Key (get from [console.groq.com](https://console.groq.com))

## 5-Minute Setup

### 1. Set Environment Variable

**Windows (PowerShell):**
```powershell
$env:GROQ_API_KEY="gsk_your_api_key_here"
```

**Linux/Mac:**
```bash
export GROQ_API_KEY="gsk_your_api_key_here"
```

### 2. Start Backend

```bash
cd backend
mvn spring-boot:run -pl bankpilot-app
```

✅ Backend runs on `http://localhost:8080/api/v1`

### 3. Start Frontend

Open a new terminal:

```bash
cd frontend
npm install  # First time only
npm start
```

✅ Frontend runs on `http://localhost:4200`

### 4. Test the Chatbot

1. Open browser: `http://localhost:4200`
2. Click **"Ask Loan360 AI"** button (bottom-right corner)
3. Try asking:
   - "What documents do I need?"
   - "Am I eligible for a loan?"
   - "How do I track my application?"

## API Testing (Optional)

Test the backend API directly:

```bash
curl -X POST http://localhost:8080/api/v1/api/v1/assistant/chat \
  -H "Content-Type: application/json" \
  -H "x-api-key: bp_valid" \
  -d '{
    "message": "What is a home loan?",
    "history": []
  }'
```

## Troubleshooting

### "AI assistant is temporarily unavailable"

**Cause:** GROQ API key not set or invalid

**Fix:**
1. Check environment variable: `echo $env:GROQ_API_KEY` (PowerShell) or `echo $GROQ_API_KEY` (bash)
2. Set the key correctly
3. Restart the backend application

### "Connection refused" or 404 errors

**Cause:** Backend not running or wrong URL

**Fix:**
1. Verify backend is running: check for log message "Started BankPilotApplication"
2. Check URL: `http://localhost:8080/api/v1`

### Frontend build errors

**Fix:**
```bash
cd frontend
rm -rf node_modules package-lock.json
npm install
```

## Configuration Options

### Change AI Model

```powershell
$env:GROQ_MODEL="llama-3.3-70b-versatile"
```

**Available models:**
- `openai/gpt-oss-20b` (default, fastest)
- `llama-3.3-70b-versatile` (more capable)
- `mixtral-8x7b-32768` (long context)
- `gemma2-9b-it` (efficient)

## Project Structure

```
bank-pilot/
├── backend/
│   └── bankpilot-app/
│       └── src/main/java/com/bankpilot/
│           └── assistant/          # 🆕 GROQ integration
│               ├── controller/     # REST API
│               ├── service/        # Business logic
│               ├── dto/            # Request/Response
│               └── exception/      # Error handling
├── frontend/
│   └── src/app/
│       ├── core/assistant/         # 🆕 API service
│       └── shared/assistant/       # 🆕 Updated UI component
└── docs/
    ├── groq-integration-setup.md   # Detailed setup
    └── groq-integration-summary.md # Implementation summary
```

## Documentation

- **[Detailed Setup Guide](docs/groq-integration-setup.md)** - Full configuration options
- **[Implementation Summary](docs/groq-integration-summary.md)** - Architecture and design
- **[Python Reference](docs/python-code-for-grok.py)** - Original reference implementation

## Support

For issues or questions:
1. Check troubleshooting section above
2. Review detailed docs in `docs/` folder
3. Check application logs in backend console

## Next Steps

After basic setup works:
1. ✅ Verify tests pass: `cd backend && mvn test`
2. ✅ Check coverage: `mvn verify`
3. ✅ Read detailed setup guide for production deployment
4. ✅ Configure monitoring and logging

---

**Happy coding!** 🚀
