import { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { HomeComponent } from './features/home/home.component';
import { LoanJourneyComponent } from './features/loan-journey/loan-journey.component';
import { LoginComponent } from './features/login/login.component';
import { SignupComponent } from './features/signup/signup.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Sign in | Loan360 AI' },
  { path: 'signup', component: SignupComponent, title: 'Create account | Loan360 AI' },
  { path: 'home', component: HomeComponent, canActivate: [authGuard], title: 'Home | Loan360 AI' },
  { path: 'loan', component: LoanJourneyComponent, canActivate: [authGuard], title: 'Apply for a loan | Loan360 AI' },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
];
