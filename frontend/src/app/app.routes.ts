import { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { HomeComponent } from './features/home/home.component';
import { LoginComponent } from './features/login/login.component';
import { LoanAssistantComponent } from './features/loan-assistant/loan-assistant.component';
import { SignupComponent } from './features/signup/signup.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Sign in | BankPilot' },
  { path: 'signup', component: SignupComponent, title: 'Create account | BankPilot' },
  { path: 'home', component: HomeComponent, canActivate: [authGuard], title: 'Home | BankPilot' },
  { path: 'loan', component: LoanAssistantComponent, canActivate: [authGuard], title: 'Loan Assistant | BankPilot' },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
];
