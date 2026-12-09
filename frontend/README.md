# BankPilot Frontend

Angular 18 web app for BankPilot: login, sign-up (with a demo MFA step), and the customer dashboard.
It calls the BankPilot backend through the dev-server proxy in `proxy.conf.json`.

## Run it locally

All commands below run from the **`frontend` folder**, not the repository root. Running from the root is the usual cause of "cannot find tsconfig" or "angular.json not found" errors.

```bash
cd frontend
npm install        # first time only, or after pulling new changes (node_modules is not in git)
npm start          # starts the dev server at http://localhost:4200
```

The backend must be running on port 8080 (`http://localhost:8080/api/v1`). See the backend README for how to start it.

## Manual test

1. Open http://localhost:4200 and click **Create an account**.
2. Fill in the form, then enter the 6-digit code shown on screen.
3. You should land on the dashboard.

## Tests and build

```bash
npm test                  # unit tests (Karma + Jasmine, headless Chrome)
npm run build             # production build into dist/
```

## Known limits (demo)

- The MFA code is shown on screen; nothing is sent by SMS or email.
- Profile type is stored by the backend only as INDIVIDUAL, so the choice made at sign-up is not persisted yet.
- Accounts and loans, notifications, and other data are empty for new users until the backend creates them.
- The backend stores data in memory, so accounts are lost when it restarts.
