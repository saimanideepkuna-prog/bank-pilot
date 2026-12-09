# BankPilot BDD acceptance tests

This suite uses pytest-bdd to exercise BankPilot through its HTTP API and Angular
browser interface. It tests the implemented customer, loan, notification, branch,
officer, booking, feedback, signup, login, and demo-MFA journeys.

Gherkin scenarios live in `features/`; pytest scenario tests and shared fixtures
live in `steps/`.

## Requirements

- Python 3.14 or newer
- The backend running at `http://localhost:8080/api/v1`
- For browser tests, the Angular frontend running at `http://localhost:4200` and
  Chrome or Chromium available to Selenium

Start the applications in separate terminals:

```powershell
cd backend
mvn spring-boot:run
```

```powershell
cd frontend
npm start
```

Install the shared Python dependencies from the repository root:

```powershell
uv sync --extra test
```

Run the API BDD scenarios from the repository root:

```powershell
uv run pytest qa_bdd/steps
```

Run the Python assistant tests and enforce the coverage threshold:

```powershell
uv run pytest assistant-python/tests --cov=loan_assistant --cov-branch --cov-fail-under=80
```

The browser scenario is opt-in. Set `BANKPILOT_FRONTEND_URL` to enable it:

```powershell
$env:BANKPILOT_FRONTEND_URL = "http://localhost:4200"
uv run pytest qa_bdd/steps -m frontend
```

The API base URL can be overridden with `BANKPILOT_API_URL` or `--api-base-url`.
The default is `http://localhost:8080/api/v1`. Use `--headed` to display the
browser instead of running Chrome headlessly.

The service is a demo application: MFA codes are shown in the UI, API keys are
issued by signup/login, and the backend does not persist the signup profile type
selected in the browser.

## Known feature gaps

The Angular app now includes a `/loan` assistant screen with chat, eligibility
analysis, application-draft creation, officer discovery, and consultation
booking. The BDD browser scenarios still cover signup and authentication rather
than that screen; assistant-specific behavior is covered by Angular unit tests
and Python service tests. The BDD API scenarios continue to cover the existing
loan, officer, and booking endpoints.

Premium access, profile re-verification, Open Banking/Account Aggregator,
community workflows, audio/chat consultations, directions, and a notifications
screen are not implemented in this demo.
