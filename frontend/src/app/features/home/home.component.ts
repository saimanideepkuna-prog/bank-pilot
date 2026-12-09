import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { ProfileType } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';

/** Placeholder landing page shown after a successful login. */
@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, SiteHeaderComponent, SiteFooterComponent],
  template: `
    <app-site-header />

    <main class="bp-main">
      <div class="container">
        <section class="card bp-card p-4 p-md-5">
          @if (auth.session(); as session) {
            <h1 class="h3 fw-bold mb-1">Welcome, {{ session.username }}</h1>
            <p class="text-secondary mb-4">
              You are signed in as a {{ session.userType === 'CUSTOMER' ? 'customer' : 'bank employee' }}.
            </p>
            @if (session.profileType) {
              <p class="mb-4">Profile type: <strong>{{ profileTypeLabel(session.profileType) }}</strong></p>
            }
          }
          <div class="d-flex flex-wrap gap-2">
            @if (auth.session()?.userType === 'CUSTOMER') {
              <a routerLink="/loan" class="btn btn-primary">Apply for a loan</a>
              <a routerLink="/booking" class="btn btn-primary">Book Consultation</a>
              <a routerLink="/notifications" class="btn btn-outline-primary">View notifications</a>
            }
            <button type="button" class="btn btn-outline-secondary" (click)="logout()">Sign out</button>
          </div>
        </section>
      </div>
    </main>

    <app-site-footer />
  `,
})
export class HomeComponent {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  profileTypeLabel(type: ProfileType): string {
    const labels: Record<ProfileType, string> = {
      INDIVIDUAL: 'Individual',
      JOINT: 'Joint account holder',
      SMALL_BUSINESS: 'Small business',
    };
    return labels[type];
  }

  logout(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}
