import { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { LoginComponent } from './features/login/login.component';
import { SignupComponent } from './features/signup/signup.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Sign in | BankPilot' },
  { path: 'signup', component: SignupComponent, title: 'Create account | BankPilot' },
  { path: 'home', component: DashboardComponent, canActivate: [authGuard], title: 'Dashboard | BankPilot' },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
];
