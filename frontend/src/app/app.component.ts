import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { LanguageService } from './core/language.service';
import { AssistantComponent } from './shared/assistant.component';

/**
 * App shell: CitizenOS-style left sidebar + routed pages + the floating assistant.
 * The assistant is rendered here (not per page) so it follows the citizen
 * everywhere — "the front door, not the product" (spec §7.1).
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, AssistantComponent],
  template: `
    @if (auth.isLoggedIn()) {
      <div class="layout">
        <aside class="sidebar">
          <div class="brand">
            <span class="logo">से</span>
            <div>
              <div class="brand-name">SahajSetu</div>
              <div class="brand-tag">{{ i18n.t('app.tagline') }}</div>
            </div>
          </div>

          <nav>
            <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
              🏠 {{ i18n.t('nav.home') }}</a>
            <a routerLink="/schemes" routerLinkActive="active">📋 {{ i18n.t('nav.schemes') }}</a>
            <a routerLink="/vault" routerLinkActive="active">🗂️ {{ i18n.t('nav.vault') }}</a>
            <a routerLink="/track" routerLinkActive="active">🕑 {{ i18n.t('nav.track') }}</a>
          </nav>

          <div class="sidebar-footer">
            <button class="lang-toggle" (click)="switchLanguage()">
              {{ i18n.lang() === 'en' ? 'हिंदी' : 'English' }}
            </button>
            <button class="btn-secondary" (click)="logout()">{{ i18n.t('nav.logout') }}</button>
          </div>
        </aside>

        <main class="content">
          <router-outlet />
        </main>
      </div>
      <app-assistant />
    } @else {
      <main>
        <router-outlet />
      </main>
    }
  `,
  styles: [`
    .layout { display: flex; min-height: 100vh; }
    .sidebar {
      width: 230px; flex-shrink: 0;
      background: var(--panel);
      border-right: 1px solid var(--border);
      display: flex; flex-direction: column;
      padding: 1.1rem .9rem;
      position: sticky; top: 0; height: 100vh;
    }
    .brand { display: flex; gap: .6rem; align-items: center; margin-bottom: 1.6rem; }
    .logo {
      width: 38px; height: 38px; border-radius: 10px;
      background: var(--saffron); color: #14100a;
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 1.05rem;
    }
    .brand-name { font-weight: 700; letter-spacing: .3px; }
    .brand-tag { font-size: .62rem; color: var(--muted); max-width: 150px; line-height: 1.3; }
    nav { display: flex; flex-direction: column; gap: .25rem; flex: 1; }
    nav a {
      color: var(--muted); text-decoration: none; font-weight: 500;
      padding: .55rem .7rem; border-radius: 8px;
    }
    nav a:hover { background: var(--card-hover); text-decoration: none; color: var(--ink); }
    nav a.active { background: var(--card-hover); color: var(--ink); border-left: 3px solid var(--saffron); }
    .sidebar-footer { display: flex; flex-direction: column; gap: .5rem; }
    .lang-toggle { background: var(--saffron); color: #14100a; font-weight: 600; }
    .content { flex: 1; min-width: 0; }

    @media (max-width: 720px) {
      .layout { flex-direction: column; }
      .sidebar { width: 100%; height: auto; position: static; flex-direction: row;
                 align-items: center; gap: .8rem; }
      .brand { margin-bottom: 0; }
      nav { flex-direction: row; }
      .sidebar-footer { flex-direction: row; margin-left: auto; }
    }
  `],
})
export class AppComponent {
  readonly auth = inject(AuthService);
  readonly i18n = inject(LanguageService);
  private router = inject(Router);

  /**
   * Language switch reloads the page: UI labels would switch instantly anyway,
   * but scheme names, rule reasons, checklists and notifications are rendered
   * by the BACKEND in the active language (X-Language header) — a full reload
   * guarantees every piece of content is refetched consistently.
   */
  switchLanguage(): void {
    this.i18n.toggle();
    window.location.reload();
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
