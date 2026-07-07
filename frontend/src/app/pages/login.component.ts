import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { LanguageService } from '../core/language.service';

/** Login + registration on one card — toggled, since both are two fields apart. */
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="container login-wrap">
      <div class="card login-card">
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

          <button class="btn-primary" type="submit" [disabled]="busy()">
            {{ registering() ? i18n.t('auth.register') : i18n.t('auth.login') }}
          </button>
        </form>

        <p>
          <a href="javascript:void(0)" (click)="registering.set(!registering())">
            {{ registering() ? i18n.t('auth.toggleToLogin') : i18n.t('auth.toggleToRegister') }}
          </a>
        </p>
      </div>
    </div>
  `,
  styles: [`
    .login-wrap { display: flex; justify-content: center; padding-top: 4rem; }
    .login-card { width: 100%; max-width: 400px; }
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
