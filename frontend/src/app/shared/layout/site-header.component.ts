import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Top bar shared by the login, signup and home pages. */
@Component({
  selector: 'app-site-header',
  standalone: true,
  imports: [RouterLink],
  template: `
    <header class="bp-site-header py-3">
      <div class="container d-flex align-items-center justify-content-between">
        <a class="bp-brand" routerLink="/login">BankPilot</a>
        <span class="bp-brand-tagline d-none d-sm-inline">Loans, applications and officer consultations</span>
      </div>
    </header>
  `,
})
export class SiteHeaderComponent {}
