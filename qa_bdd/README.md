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

Install the QA dependencies and run the API scenarios from the repository root:

```powershell
cd qa_bdd
uv sync
uv run pytest
```

The browser scenario is opt-in. Set `BANKPILOT_FRONTEND_URL` to enable it:

```powershell
$env:BANKPILOT_FRONTEND_URL = "http://localhost:4200"
uv run pytest -m frontend
```

The API base URL can be overridden with `BANKPILOT_API_URL` or `--api-base-url`.
The default is `http://localhost:8080/api/v1`. Use `--headed` to display the
browser instead of running Chrome headlessly.

The service is a demo application: MFA codes are shown in the UI, API keys are
issued by signup/login, and the backend does not persist the signup profile type
selected in the browser.

## Known feature gaps

The slides describe premium-tier access and profile re-verification, AI-guided
product/document recommendations in the browser, and officer discovery/booking
in the browser. The current backend contract does not implement premium access
or re-verification, and the Angular app has no loan, notification, or booking
screens. Those requirements cannot be covered as UI journeys until those
features are implemented; the corresponding backend API journeys are covered
where endpoints exist.
