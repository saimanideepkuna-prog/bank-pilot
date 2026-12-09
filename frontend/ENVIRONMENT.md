# Frontend Environment Profiles

This document describes the available environment profiles for the BankPilot Angular frontend application.

## Available Profiles

### 1. Development (default)
- **File**: `src/environments/environment.ts`
- **API URL**: `http://localhost:8080/api/v1`
- **Features**: Debug tools enabled, full source maps, no optimization
- **Log Level**: debug

### 2. Staging
- **File**: `src/environments/environment.staging.ts`
- **API URL**: `https://staging-api.bankpilot.com/api/v1`
- **Features**: Debug tools enabled, source maps, optimized build
- **Log Level**: info

### 3. Production
- **File**: `src/environments/environment.production.ts`
- **API URL**: `https://api.bankpilot.com/api/v1`
- **Features**: Debug tools disabled, no source maps, fully optimized
- **Log Level**: error

## Running the Application

### Development Mode
```bash
cd frontend
npm start
# or
ng serve
# or explicitly
ng serve --configuration=development
```

### Staging Mode
```bash
cd frontend
ng serve --configuration=staging
```

### Production Build
```bash
cd frontend
ng build --configuration=production
```

### Staging Build
```bash
cd frontend
ng build --configuration=staging
```

## Using Environment Variables in Code

Import the environment configuration in your TypeScript files:

```typescript
import { environment } from '../environments/environment';

// Access environment variables
const apiUrl = environment.apiUrl;
const isProduction = environment.production;

if (environment.enableDebugTools) {
  console.log('Debug mode enabled');
}
```

## Proxy Configuration

The development environment uses a proxy configuration (`proxy.conf.json`) to route `/api/v1` requests to the local backend server at `http://localhost:8080`.

This avoids CORS issues during local development.

## Customizing Environment Files

To add new environment-specific variables:

1. Add the property to all environment files
2. Update the environment interface if using TypeScript strict mode
3. Use the variable in your components/services via the environment import

Example:
```typescript
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8080/api/v1',
  appName: 'BankPilot',
  enableDebugTools: true,
  logLevel: 'debug',
  // Add your custom variables here
  featureFlags: {
    newLoanFlow: true,
    advancedSearch: false
  }
};
```

## Important Notes

- Never commit sensitive data (API keys, passwords) to environment files
- Use environment variables or secure vaults for secrets in production
- The `environment.ts` file is used by default and replaced by Angular CLI during build based on the configuration
- Always test your build with the target configuration before deploying
