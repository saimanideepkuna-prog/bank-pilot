import { Component, ElementRef, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { AppNotification, Profile } from '../../core/profile/profile.models';
import { ProfileService } from '../../core/profile/profile.service';
import { SiteFooterComponent } from '../../shared/layout/site-footer.component';
import { AssistantComponent } from '../../shared/assistant/assistant.component';
import { SiteHeaderComponent } from '../../shared/layout/site-header.component';

/**
 * Showcase photos for the looping strip. Licences (Wikimedia Commons):
 * loan-home: "Modern house exterior with red roof..." (CC BY 2.0);
 * document-check: "Copies of documents from Patagonia (1528328)" (CC BY-SA 4.0);
 * branch-officers: "Bank of Montreal building in Winnipeg" (CC BY-SA 4.0);
 * real-time-alerts: "Tablet hands" (CC0); officer-meeting: "Asian Development Bank Officer Meets Environment
 * Advisor, Dhaka" (public domain); family-plan: "Family photo 2000s" (CC0); secure-padlocks: "Three padlocks" (CC0).
 */
export const SHOWCASE_ITEMS = [
  { src: 'images/loan-home.jpg', alt: 'Modern house with a red roof and garden', caption: 'Home loans', text: 'Guided eligibility for your next home.' },
  { src: 'images/document-check.jpg', alt: 'Printed documents on a desk', caption: 'Smart document checks', text: 'Payslips and statements are checked for mismatches.' },
  { src: 'images/branch-officers.jpg', alt: 'Bank building in the city', caption: 'Branches near you', text: 'Find a branch or loan officer by PIN code.' },
  { src: 'images/real-time-alerts.jpg', alt: 'Hands holding a tablet', caption: 'Real-time alerts', text: 'Know about pending documents and approvals at once.' },
  { src: 'images/officer-meeting.jpg', alt: 'A bank officer meeting an advisor', caption: 'Human help when needed', text: 'Book a video consultation with a loan officer.' },
  { src: 'images/family-plan.jpg', alt: 'A family photo', caption: 'Plan for your family', text: 'Choose a loan that fits your household budget.' },
  { src: 'images/secure-padlocks.jpg', alt: 'Three padlocks', caption: 'Secure by design', text: 'Your data is protected at every step.' },
] as const;

export const LOAN_PRODUCTS = ['Home', 'Personal', 'Business', 'Vehicle', 'Education'] as const;

export const HOW_IT_WORKS = [
  { title: 'Describe your need', text: 'Tell us what you need the money for, in your own words.' },
  { title: 'Get guidance', text: 'See a suggested product, the documents you need and likely eligibility.' },
  { title: 'Upload documents', text: 'Our checks flag gaps or mismatches before the officer reviews them.' },
  { title: 'Track and receive funds', text: 'Follow each stage and get alerts until disbursal.' },
] as const;

/** Sample figures for the demo; not real bank statistics. */
export const ACHIEVEMENTS = [
  { value: '120K+', label: 'Applications guided' },
  { value: '4.8 / 5', label: 'Customer rating' },
  { value: '48 hrs', label: 'Average first decision' },
  { value: '18', label: 'Partner branches' },
] as const;

/** Customer dashboard: nav bar with notification and application status icons, static Loan360 information. */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [RouterLink, SiteHeaderComponent, SiteFooterComponent, AssistantComponent],
  templateUrl: './dashboard.component.html',
  styles: [
    `
      .bp-nav {
        background: #fff;
        border-bottom: 1px solid var(--bp-border);
        box-shadow: 0 2px 10px rgba(11, 61, 145, 0.06);
        position: sticky;
        top: 0;
        z-index: 10;
      }
      .bp-nav-icon {
        align-items: center;
        background: var(--bp-page-bg);
        border: 1px solid var(--bp-border);
        border-radius: 50%;
        color: var(--bp-primary);
        display: inline-flex;
        height: 2.5rem;
        justify-content: center;
        position: relative;
        text-decoration: none;
        width: 2.5rem;
      }
      .bp-nav-icon:hover,
      .bp-nav-icon:focus-visible {
        background: var(--bp-primary);
        color: #fff;
      }
      .bp-nav-badge {
        background: var(--bp-accent);
        border-radius: 999px;
        color: var(--bp-text);
        font-size: 0.7rem;
        font-weight: 700;
        line-height: 1;
        padding: 0.2rem 0.4rem;
        position: absolute;
        right: -0.3rem;
        top: -0.3rem;
      }
      .bp-hero {
        background: linear-gradient(135deg, var(--bp-primary) 0%, var(--bp-primary-dark) 100%);
        border-radius: 1rem;
        color: #fff;
      }
      .bp-hero h1,
      .bp-hero h2,
      .bp-hero p {
        color: #fff;
      }
      .bp-eyebrow {
        color: #ffe08a;
        font-size: 0.78rem;
        font-weight: 700;
        letter-spacing: 0.08em;
        text-transform: uppercase;
      }
      .bp-hero-cta .btn-light {
        color: var(--bp-primary-dark);
      }
      .bp-hero-cta .btn-outline-light {
        border-color: rgba(255, 255, 255, 0.8);
      }
      .bp-panel {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 1rem;
        box-shadow: 0 6px 20px rgba(11, 61, 145, 0.06);
        height: 100%;
        padding: 1.5rem;
      }
      .bp-section-title {
        color: var(--bp-primary-dark);
        font-size: 0.8rem;
        font-weight: 700;
        letter-spacing: 0.06em;
        text-transform: uppercase;
      }
      .bp-chip {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 999px;
        color: var(--bp-primary-dark);
        display: inline-block;
        font-size: 0.9rem;
        font-weight: 600;
        padding: 0.4rem 0.9rem;
      }
      .bp-step-number {
        align-items: center;
        background: var(--bp-accent);
        border-radius: 50%;
        color: var(--bp-text);
        display: inline-flex;
        font-weight: 700;
        height: 2rem;
        justify-content: center;
        width: 2rem;
      }
      .bp-stat {
        background: var(--bp-page-bg);
        border-radius: 0.85rem;
        padding: 1rem;
        text-align: center;
      }
      .bp-stat-value {
        color: var(--bp-primary);
        font-size: 1.6rem;
        font-weight: 800;
        line-height: 1.1;
      }
      .bp-stat-label {
        color: var(--bp-muted);
        font-size: 0.85rem;
      }
      /* Manual horizontal strip: moves only when the reader drags, scrolls, or presses the buttons. */
      .bp-flow {
        display: flex;
        gap: 1rem;
        overflow-x: auto;
        overscroll-behavior-x: contain;
        padding: 0.25rem 0.25rem 1rem;
        scroll-behavior: smooth;
        scroll-snap-type: x mandatory;
        scrollbar-color: var(--bp-primary) transparent;
        scrollbar-width: thin;
      }
      .bp-flow-card {
        background: #fff;
        border: 1px solid var(--bp-border);
        border-radius: 1rem;
        box-shadow: 0 6px 18px rgba(11, 61, 145, 0.08);
        flex: 0 0 min(78vw, 340px);
        overflow: hidden;
        scroll-snap-align: start;
      }
      .bp-flow-nav .btn {
        min-width: 2.5rem;
      }
      .bp-flow-card img {
        display: block;
        height: 190px;
        object-fit: cover;
        width: 100%;
      }
      .bp-flow-caption {
        padding: 0.9rem 1rem 1rem;
      }
      .bp-achievement-badge {
        align-items: center;
        background: var(--bp-accent);
        border-radius: 50%;
        color: var(--bp-text);
        display: inline-flex;
        height: 2.25rem;
        justify-content: center;
        width: 2.25rem;
      }
      @media (max-width: 575.98px) {
        .bp-hero {
          padding: 1.5rem !important;
        }
        .bp-flow-card img {
          height: 160px;
        }
      }
    `,
  ],
})
export class DashboardComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly profiles = inject(ProfileService);
  private readonly router = inject(Router);

  readonly session = this.auth.session;
  readonly loading = signal(true);
  readonly loadError = signal<string | null>(null);
  readonly profile = signal<Profile | null>(null);
  readonly notifications = signal<AppNotification[]>([]);

  @ViewChild('flow') private flow?: ElementRef<HTMLElement>;

  readonly showcase = SHOWCASE_ITEMS;
  readonly products = LOAN_PRODUCTS;
  readonly steps = HOW_IT_WORKS;
  readonly achievements = ACHIEVEMENTS;

  readonly greeting = computed(() => {
    const name = this.profile()?.name ?? this.session()?.username ?? '';
    return `${timeOfDayGreeting(new Date())}, ${name}`;
  });

  readonly unreadCount = computed(() => this.notifications().filter((n) => !n.read).length);

  ngOnInit(): void {
    const profileId = this.session()?.profileId;
    if (!profileId) {
      // Bank employees have no customer profile.
      this.loading.set(false);
      return;
    }

    forkJoin({
      profile: this.profiles.getProfile(profileId),
      notifications: this.profiles.listNotifications(profileId),
    }).subscribe({
      next: ({ profile, notifications }) => {
        this.profile.set(profile);
        this.notifications.set(notifications);
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set('We could not load your dashboard. Please try again shortly.');
        this.loading.set(false);
      },
    });
  }

  /** Moves the showcase one card left or right when the reader presses Previous or Next. */
  scrollShowcase(direction: -1 | 1): void {
    const strip = this.flow?.nativeElement;
    if (strip) {
      strip.scrollBy({ left: direction * strip.clientWidth * 0.8 });
    }
  }

  logout(): void {
    this.auth.logout();
    this.router.navigateByUrl('/login');
  }
}

/** Morning, afternoon or evening, based on the local hour. */
export function timeOfDayGreeting(now: Date): string {
  const hour = now.getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}
