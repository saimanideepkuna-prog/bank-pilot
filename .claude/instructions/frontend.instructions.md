# Frontend Development Instructions - BankPilot Angular 18

## Architecture Overview

The BankPilot frontend is an Angular 18 standalone application that consumes the BankPilot REST API (`backend/bankpilot-app`). The app uses signals for reactive state, Bootstrap 5.3 for UI, and follows a feature-based module structure.

**Key directories:**
- `src/app/core/` - Singleton services (auth, loan API, interceptors)
- `src/app/features/` - Feature components (login, signup, loan-journey, home, mfa)
- `src/app/shared/` - Reusable components (layout, site-header, site-footer)
- `src/environments/` - Environment configurations (dev, staging, production)

## Technology Stack

- **Framework**: Angular 18 (standalone components, no NgModules)
- **State Management**: Angular Signals (signal(), computed())
- **HTTP Client**: Angular HttpClient with interceptors
- **Styling**: Bootstrap 5.3, custom CSS
- **Testing**: Karma + Jasmine with ChromeHeadless
- **Build**: Angular CLI with esbuild

## API Integration

### Base URL Configuration

The API base URL is provided via injection token:

```typescript
import { API_BASE_URL } from './core/auth/api-base-url';

export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => environment.apiUrl
});
```

### HTTP Interceptor

API key authentication is handled automatically via `ApiKeyInterceptor` (see `core/auth/api-key.interceptor.ts`), which injects the `X-API-Key` header from the stored session.

### Service Pattern

Services use constructor injection with `inject()` function:

```typescript
@Injectable({ providedIn: 'root' })
export class LoanApiService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  createApplication(request: CreateLoanApplicationRequest): Observable<LoanApplicationResponse> {
    return this.http.post<LoanApplicationResponse>(`${this.apiBaseUrl}/loans/applications`, request);
  }
}
```

## Component Architecture

### Standalone Components

All components are standalone with explicit imports:

```typescript
@Component({
  selector: 'app-loan-journey',
  standalone: true,
  imports: [
    RouterLink,
    SiteHeaderComponent,
    OnboardStepComponent,
    // ... other imports
  ],
  providers: [LoanJourneyStore], // Component-scoped state
  template: `...`
})
export class LoanJourneyComponent {
  private readonly router = inject(Router);
  protected readonly store = inject(LoanJourneyStore);
}
```

### Signal-Based State

Use signals for reactive state management:

```typescript
export class AuthService {
  private readonly sessionState = signal<AuthSession | null>(null);
  
  readonly session = this.sessionState.asReadonly();
  readonly isAuthenticated = computed(() => this.sessionState() !== null);
}
```

### Template Syntax

- Use `@if`, `@for`, `@switch` control flow (Angular 18 syntax, not `*ngIf`, `*ngFor`)
- Use signal values with `()` syntax: `store.currentStep()`
- Use inline templates for small components, separate files for complex ones

```typescript
template: `
  @if (isAuthenticated()) {
    <p>Welcome, {{ session()?.username }}!</p>
  }
  
  @for (item of items(); track item.id) {
    <li>{{ item.name }}</li>
  }
`
```

## Styling Conventions

### Bootstrap 5.3

- Use Bootstrap utility classes: `d-flex`, `justify-content-between`, `mb-3`, `btn btn-primary`
- Custom BankPilot classes: `bp-main`, `bp-stepper`, `bp-step`, `bp-card`
- Grid system: `container`, `row`, `col-*`

### Custom CSS

Global styles in `src/styles.css`. Component-specific styles use `styles` or `styleUrls`:

```typescript
@Component({
  selector: 'app-example',
  styles: [`
    .custom-class {
      padding: 1rem;
    }
  `]
})
```

### Layout Components

- `SiteHeaderComponent` - App header with logo and nav
- `SiteFooterComponent` - Footer with copyright
- Main content wrapped in `<main class="bp-main"><div class="container">...</div></main>`

## Routing

Configure routes in `app.routes.ts` using functional guards:

```typescript
export const routes: Routes = [
  { path: '', redirectTo: '/login', pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'home', component: HomeComponent, canActivate: [authGuard] },
];
```

## State Management Patterns

### Component-Scoped Store

For complex components, create a dedicated store (see `loan-journey.store.ts`):

```typescript
@Injectable()
export class LoanJourneyStore {
  private readonly currentStepState = signal<JourneyStep>('onboard');
  
  readonly currentStep = this.currentStepState.asReadonly();
  
  nextStep(): void {
    // ... logic
    this.currentStepState.set(nextStep);
  }
}
```

Provide at component level for isolation:

```typescript
@Component({
  providers: [LoanJourneyStore],
  // ...
})
```

### Session Storage

For persistent data (auth session), use `sessionStorage`:

```typescript
sessionStorage.setItem('bankpilot.session', JSON.stringify(session));
const session = JSON.parse(sessionStorage.getItem('bankpilot.session') || 'null');
```

## Testing Standards

### Component Tests

Every component must have a `.spec.ts` file with:

1. **Imports and setup:**
```typescript
describe('LoginComponent', () => {
  let component: LoginComponent;
  let fixture: ComponentFixture<LoginComponent>;
  let authService: jasmine.SpyObj<AuthService>;

  beforeEach(async () => {
    const authSpy = jasmine.createSpyObj('AuthService', ['login']);
    
    await TestBed.configureTestingModule({
      imports: [LoginComponent, HttpClientTestingModule],
      providers: [
        { provide: AuthService, useValue: authSpy }
      ]
    }).compileComponents();

    authService = TestBed.inject(AuthService) as jasmine.SpyObj<AuthService>;
    fixture = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
  });
});
```

2. **Positive tests** - successful user flows
3. **Negative tests** - error handling, validation failures
4. **Edge cases** - empty states, boundary conditions

### Service Tests

```typescript
describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [HttpClientTestingModule],
      providers: [
        AuthService,
        { provide: API_BASE_URL, useValue: 'http://test-api' }
      ]
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });
});
```

### Coverage Requirements

- **Line coverage**: ≥80%
- **Branch coverage**: ≥80%
- Run: `npx ng test --watch=false --browsers=ChromeHeadless --code-coverage`
- Report location: `coverage/index.html`

### ChromeHeadless Setup

If Karma reports "No binary for ChromeHeadless":

```bash
# Windows
set CHROME_BIN=C:\Program Files\Google\Chrome\Application\chrome.exe

# Or use Edge
set CHROME_BIN=C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe
```

## API Contract Alignment

### Reading OpenAPI Specs

Always read the relevant API contract from `docs/api/` before implementing:

- `01-customer-profile-api.yaml` - Profile management
- `02-loan-application-api.yaml` - Loan applications
- `03-notification-status-api.yaml` - Notifications
- `04-officer-booking-api.yaml` - Officer bookings
- `05-auth-api.yaml` - Authentication

### Request/Response Models

Define TypeScript interfaces matching the OpenAPI schemas:

```typescript
export interface CreateLoanApplicationRequest {
  customerId: string;
  loanType: string;
  requestedAmount: number;
  purpose: string;
  employmentStatus?: string;
  monthlyIncome?: number;
}

export interface LoanApplicationResponse {
  id: string;
  customerId: string;
  status: 'SUBMITTED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'DISBURSED';
  loanType: string;
  requestedAmount: number;
  createdAt: string;
}
```

### Backend Behavior Reference

For details not in the OpenAPI spec, read the backend source:

- Controllers: `backend/bankpilot-app/src/main/java/com/bankpilot/*/controller/`
- Services: `backend/bankpilot-app/src/main/java/com/bankpilot/*/service/`
- DTOs: `backend/bankpilot-app/src/main/java/com/bankpilot/*/dto/`

## Error Handling

### HTTP Error Responses

Backend returns `ErrorResponse` for validation and business errors:

```typescript
export interface ErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}
```

### Error Handling Pattern

```typescript
this.authService.login(request).subscribe({
  next: (session) => {
    // Success path
  },
  error: (err: HttpErrorResponse) => {
    if (err.error?.message) {
      this.errorMessage.set(err.error.message);
    } else {
      this.errorMessage.set('An unexpected error occurred');
    }
  }
});
```

### Form Validation

Use Angular reactive forms with built-in validators:

```typescript
protected readonly loginForm = new FormGroup({
  username: new FormControl('', [Validators.required]),
  password: new FormControl('', [Validators.required, Validators.minLength(8)])
});

get usernameControl() { return this.loginForm.controls.username; }
```

Template validation feedback:

```html
@if (usernameControl.invalid && usernameControl.touched) {
  <div class="text-danger small">Username is required</div>
}
```

## Code Quality Standards

### Clean Code Principles

1. **Single Responsibility** - One component, one job
2. **DRY** - Extract reusable logic into services or utility functions
3. **Clear Naming** - `createLoanApplication()`, not `submit()`
4. **Small Functions** - Keep methods focused and under 20 lines
5. **Type Safety** - No `any` types, use strict TypeScript

### Comments

- Add JSDoc comments for public APIs and complex logic
- Explain **why**, not **what** the code does
- Reference API contracts or backend behavior when relevant

```typescript
/**
 * Calls POST /auth/login. The session is NOT stored yet: the user must pass the MFA step first.
 * Call startSession() after MFA succeeds.
 */
login(request: LoginRequest): Observable<AuthSession> {
  return this.http.post<AuthSession>(`${this.apiBaseUrl}/auth/login`, request);
}
```

### File Organization

```
src/app/
├── core/                    # Singleton services
│   ├── auth/
│   │   ├── auth.service.ts
│   │   ├── auth.service.spec.ts
│   │   ├── auth.models.ts
│   │   └── api-key.interceptor.ts
│   └── loan/
│       ├── loan-api.service.ts
│       └── loan.models.ts
├── features/                # Feature components
│   ├── login/
│   │   ├── login.component.ts
│   │   └── login.component.spec.ts
│   └── loan-journey/
│       ├── loan-journey.component.ts
│       ├── loan-journey.store.ts
│       └── *.step.component.ts
└── shared/                  # Reusable components
    └── layout/
        ├── site-header.component.ts
        └── site-footer.component.ts
```

## Build and Validation Commands

Run all commands from `frontend/`:

```bash
# Install dependencies
npm install

# Development server (uses environment.ts, proxy.conf.json)
npm start
# or
ng serve

# Build for production
npm run build:prod

# Run tests with coverage
npx ng test --watch=false --browsers=ChromeHeadless --code-coverage

# Type checking
ng build --configuration=development

# Lint (if configured)
ng lint
```

## Environment Profiles

Use environment files for configuration (see `frontend/ENVIRONMENT.md`):

- `environment.ts` - Development (localhost:8080)
- `environment.staging.ts` - Staging environment
- `environment.production.ts` - Production environment

Access via:

```typescript
import { environment } from '../environments/environment';

if (environment.production) {
  // Production-only logic
}
```

## Common Patterns

### Navigation

```typescript
private readonly router = inject(Router);

this.router.navigate(['/home']);
this.router.navigate(['/loan-journey'], { queryParams: { step: 'apply' } });
```

### Form Submission

```typescript
onSubmit(): void {
  if (this.form.invalid) {
    this.form.markAllAsTouched();
    return;
  }
  
  const request = this.form.getRawValue();
  this.service.create(request).subscribe({
    next: (response) => this.router.navigate(['/success']),
    error: (err) => this.handleError(err)
  });
}
```

### Loading States

```typescript
protected readonly isLoading = signal(false);

submit(): void {
  this.isLoading.set(true);
  this.service.action().subscribe({
    next: () => this.isLoading.set(false),
    error: () => this.isLoading.set(false)
  });
}
```

## Boundaries and Limitations

- **No backend changes**: If an API endpoint or behavior is missing, report it back to the orchestrator
- **Contract-driven**: Only consume APIs defined in `docs/api/*.yaml`
- **No new tooling**: Lint/format tools are not configured; report their absence if needed
- **Read-only references**: `backend/` and `docs/` are read-only; never modify them

## Delivery Checklist

Before marking a task complete:

1. ✅ All new components have `.spec.ts` files
2. ✅ Tests cover positive, negative, and edge cases
3. ✅ Coverage meets ≥80% for lines and branches
4. ✅ `npm run build:prod` succeeds with no errors
5. ✅ TypeScript strict checks pass
6. ✅ API contracts from `docs/api/` are followed exactly
7. ✅ No `any` types or linting violations
8. ✅ Error handling for all HTTP calls
9. ✅ Responsive UI using Bootstrap utilities
10. ✅ Manual smoke test of the feature if possible

## References

- API contracts: `docs/api/*.yaml`
- Backend source (read-only): `backend/bankpilot-app/src/main/java/com/bankpilot/`
- Flow documentation: `docs/flow.md`
- Environment setup: `frontend/ENVIRONMENT.md`
- Project structure: `frontend/README.md` (if exists)
