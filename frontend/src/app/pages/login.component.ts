import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { LanguageService } from '../core/language.service';

/**
 * Entry page = landing + auth in one. The left panel pitches the product
 * (this is the first thing a citizen ever sees); the right panel signs them in.
 * The language toggle is available BEFORE login — a Hindi-first citizen should
 * never have to read English to get in.
 */
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="landing">
      <!-- Top bar: brand + language, always visible -->
      <header class="topbar">
        <div class="brand">
          <span class="logo">से</span>
          <span class="brand-name">SahajSetu</span>
          <span class="brand-tag">{{ i18n.t('app.tagline') }}</span>
        </div>
        <button class="lang-toggle" (click)="switchLanguage()">
          {{ i18n.lang() === 'en' ? 'हिंदी' : 'English' }}
        </button>
      </header>

      <div class="split">
        <!-- Left: the pitch -->
        <section class="pitch">
          <h1>{{ i18n.t('landing.headline') }}</h1>
          <p class="sub">{{ i18n.t('landing.sub') }}</p>

          <div class="points">
            <div class="point">
              <span class="point-icon">💬</span>
              <div>
                <strong>{{ i18n.t('landing.p1.title') }}</strong>
                <p>{{ i18n.t('landing.p1.text') }}</p>
              </div>
            </div>
            <div class="point">
              <span class="point-icon">✅</span>
              <div>
                <strong>{{ i18n.t('landing.p2.title') }}</strong>
                <p>{{ i18n.t('landing.p2.text') }}</p>
              </div>
            </div>
            <div class="point">
              <span class="point-icon">📄</span>
              <div>
                <strong>{{ i18n.t('landing.p3.title') }}</strong>
                <p>{{ i18n.t('landing.p3.text') }}</p>
              </div>
            </div>
          </div>

          <p class="trust muted">{{ i18n.t('landing.trust') }}</p>
        </section>

        <!-- Right: the auth card -->
        <section class="auth">
          <div class="card auth-card">
            <h2>{{ registering() ? i18n.t('auth.register') : i18n.t('auth.login') }}</h2>

            <form (ngSubmit)="submit()">
              @if (registering()) {
                <div class="form-row">
                  <label class="field-label">{{ i18n.t('auth.fullName') }}</label>
                  <input name="fullName" [(ngModel)]="fullName" required />
                </div>
              }
              <div class="form-row">
                <label class="field-label">{{ i18n.t('auth.email') }}</label>
                <input name="email" type="email" [(ngModel)]="email" required />
              </div>
              <div class="form-row">
                <label class="field-label">{{ i18n.t('auth.password') }}</label>
                <input name="password" type="password" [(ngModel)]="password" required minlength="8" />
              </div>

              @if (error()) {
                <p class="error-text">{{ error() }}</p>
              }

              <button class="btn-primary wide" type="submit" [disabled]="busy()">
                {{ busy() ? '…' : (registering() ? i18n.t('auth.register') : i18n.t('auth.login')) }}
              </button>
            </form>

            <p class="switch-mode">
              <a href="javascript:void(0)" (click)="registering.set(!registering())">
                {{ registering() ? i18n.t('auth.toggleToLogin') : i18n.t('auth.toggleToRegister') }}
              </a>
            </p>
          </div>
        </section>
      </div>
    </div>
  `,
  styles: [`
    .landing { min-height: 100vh; display: flex; flex-direction: column; }
    .topbar {
      display: flex; align-items: center; justify-content: space-between;
      padding: .9rem 2rem; border-bottom: 1px solid var(--border); background: var(--panel);
    }
    .brand { display: flex; align-items: center; gap: .6rem; }
    .logo {
      width: 36px; height: 36px; border-radius: 9px; background: var(--saffron);
      color: #14100a; display: flex; align-items: center; justify-content: center; font-weight: 700;
    }
    .brand-name { font-weight: 700; font-size: 1.1rem; }
    .brand-tag { color: var(--muted); font-size: .78rem; margin-left: .4rem; }
    .lang-toggle { background: var(--saffron); color: #14100a; font-weight: 600; }

    .split {
      flex: 1; display: grid; grid-template-columns: 1.2fr 1fr; gap: 2rem;
      max-width: 1080px; width: 100%; margin: 0 auto; padding: 3rem 2rem;
      align-items: center;
    }
    .pitch h1 { font-size: 2.1rem; line-height: 1.2; margin-bottom: .8rem; }
    .sub { color: var(--muted); font-size: 1.02rem; max-width: 480px; }
    .points { margin: 1.6rem 0; display: flex; flex-direction: column; gap: 1.1rem; }
    .point { display: flex; gap: .9rem; align-items: flex-start; }
    .point-icon {
      width: 40px; height: 40px; flex-shrink: 0; border-radius: 10px;
      background: var(--card); border: 1px solid var(--border);
      display: flex; align-items: center; justify-content: center; font-size: 1.1rem;
    }
    .point p { margin: .15rem 0 0; color: var(--muted); font-size: .92rem; max-width: 420px; }
    .trust { font-size: .85rem; }

    .auth-card { padding: 1.6rem; }
    .wide { width: 100%; margin-top: .3rem; }
    .switch-mode { text-align: center; margin-top: 1rem; }

    @media (max-width: 820px) {
      .split { grid-template-columns: 1fr; padding: 1.6rem 1.2rem; gap: 1.2rem; }
      .pitch h1 { font-size: 1.6rem; }
      .brand-tag { display: none; }
    }
  `],
})
export class LoginComponent {
  readonly i18n = inject(LanguageService);
  private auth = inject(AuthService);
  private router = inject(Router);

  registering = signal(false);
  busy = signal(false);
  error = signal<string | null>(null);

  fullName = '';
  email = '';
  password = '';

  switchLanguage(): void {
    this.i18n.toggle();
    window.location.reload();
  }

  submit(): void {
    this.busy.set(true);
    this.error.set(null);

    const request$ = this.registering()
      ? this.auth.register(this.email, this.password, this.fullName)
      : this.auth.login(this.email, this.password);

    request$.subscribe({
      next: () => this.router.navigate(['/']),
      error: err => {
        this.busy.set(false);
        this.error.set(err?.error?.message ?? 'Something went wrong — please try again.');
      },
    });
  }
}
