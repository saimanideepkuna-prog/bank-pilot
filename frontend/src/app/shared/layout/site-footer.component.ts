import { Component } from '@angular/core';

/** Footer shared by the login, signup and home pages. */
@Component({
  selector: 'app-site-footer',
  standalone: true,
  template: `
    <footer class="bp-site-footer py-3 mt-auto">
      <div class="container d-flex flex-column flex-sm-row justify-content-between gap-2">
        <span>&copy; {{ year }} BankPilot. Demo application, not a real bank.</span>
        <span>Your session ends when you close this tab.</span>
      </div>
    </footer>
  `,
})
export class SiteFooterComponent {
  readonly year = new Date().getFullYear();
}
