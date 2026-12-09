import { Routes } from '@angular/router';

import { authGuard } from './core/auth/auth.guard';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { LoanJourneyComponent } from './features/loan-journey/loan-journey.component';
import { LoginComponent } from './features/login/login.component';
import { NotificationsComponent } from './features/notifications/notifications.component';
import { SignupComponent } from './features/signup/signup.component';
import { TrackingComponent } from './features/tracking/tracking.component';
import { BookingComponent } from './features/booking/booking.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, title: 'Sign in | Loan360 AI' },
  { path: 'signup', component: SignupComponent, title: 'Create account | Loan360 AI' },
  { path: 'home', component: DashboardComponent, canActivate: [authGuard], title: 'Dashboard | Loan360 AI' },
  { path: 'loan', component: LoanJourneyComponent, canActivate: [authGuard], title: 'Apply for a loan | Loan360 AI' },
  {
    path: 'notifications',
    component: NotificationsComponent,
    canActivate: [authGuard],
    title: 'Notifications | Loan360 AI',
  },
  { path: 'booking', component: BookingComponent, canActivate: [authGuard], title: 'Book Consultation | Loan360 AI' },
  { path: 'tracking/:applicationId', component: TrackingComponent, canActivate: [authGuard], title: 'Track Application | Loan360 AI' },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
];
