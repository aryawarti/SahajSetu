import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { API } from '../core/api';
import { LanguageService } from '../core/language.service';
import { Application, ProfileField, Verdict } from '../core/models';

/**
 * Discovery: every configured service, evaluated against MY profile, best first.
 * The chips on top mirror the profile facts driving the verdicts ("Based on your
 * profile"). Starting an application registers it with application-service
 * (tracking begins) and routes into the Apply journey.
 */
@Component({
  selector: 'app-schemes',
  standalone: true,
  imports: [],
  template: `
    <div class="container">
      <h1>{{ i18n.t('schemes.title') }}</h1>
      <p class="muted">{{ i18n.t('schemes.subtitle') }}</p>

      <div class="chips">
        @for (chip of profileChips(); track chip) {
          <span class="chip">{{ chip }}</span>
        }
      </div>

      @if (loading()) {
        <p>{{ i18n.t('loading') }}</p>
      }

      @for (match of matches(); track match.serviceId) {
        <div class="card" [class.dimmed]="match.verdict === 'NOT_ELIGIBLE'">
          <div class="head">
            <h2>{{ match.name }}</h2>
            <span class="badge" [class]="badgeClass(match.verdict)">
              {{ i18n.t('verdict.' + match.verdict) }}
            </span>
          </div>
          <p class="muted">{{ match.description }}</p>

          <details>
            <summary>{{ i18n.t('schemes.details') }}</summary>
            <ul>
              @for (rule of match.rules; track rule.field) {
                <li>
                  <strong [class]="'status-' + rule.status">{{ rule.status }}</strong>
                  — {{ rule.reason }}
                  @if (rule.actual) { <span class="muted">(you: {{ rule.actual }})</span> }
                </li>
              }
            </ul>
          </details>

          @if (applied().has(match.serviceId)) {
            <button class="btn-secondary" (click)="open(match.serviceId)">
              {{ i18n.t('schemes.tracking') }} ✓
            </button>
          } @else {
            <button class="btn-primary" (click)="start(match.serviceId)">
              {{ i18n.t('schemes.apply') }} →
            </button>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .chips { margin: .4rem 0 1rem; }
    .head { display: flex; align-items: center; gap: 1rem; flex-wrap: wrap; }
    .card.dimmed { opacity: .6; }
    details { margin: .6rem 0 1rem; }
    summary { cursor: pointer; color: var(--blue); font-weight: 600; }
    .status-PASS { color: var(--green); }
    .status-FAIL { color: var(--danger); }
    .status-MISSING_DATA { color: var(--warn); }
  `],
})
export class SchemesComponent {
  readonly i18n = inject(LanguageService);
  private http = inject(HttpClient);
  private router = inject(Router);

  matches = signal<Verdict[]>([]);
  loading = signal(true);
  applied = signal<Set<string>>(new Set());
  profileChips = signal<string[]>([]);

  ngOnInit(): void {
    this.http.get<Verdict[]>(`${API.eligibility}/eligibility/matches`)
      .subscribe({
        next: matches => { this.matches.set(matches); this.loading.set(false); },
        error: () => this.loading.set(false),
      });

    this.http.get<Application[]>(`${API.application}/applications/me`)
      .subscribe({
        next: apps => this.applied.set(new Set(apps.map(a => a.serviceId))),
        error: () => {},
      });

    this.http.get<ProfileField[]>(`${API.identity}/profile/me`).subscribe(fields => {
      const byKey = new Map(fields.map(f => [f.key, f.value]));
      const chips: string[] = [];
      if (byKey.has('state')) chips.push(byKey.get('state')!);
      if (byKey.has('annualIncome')) chips.push('₹' + byKey.get('annualIncome'));
      if (byKey.has('category')) chips.push(byKey.get('category')!);
      if (byKey.get('isStudent') === 'true') chips.push('Student');
      this.profileChips.set(chips);
    });
  }

  /** Register the application (tracking starts) then enter the guided journey. */
  start(serviceId: string): void {
    this.http.post(`${API.application}/applications`, { serviceId }).subscribe({
      next: () => this.open(serviceId),
      error: err => {
        // 409 = already tracked → just open it.
        if (err?.status === 409) this.open(serviceId);
      },
    });
  }

  open(serviceId: string): void {
    this.router.navigate(['/apply', serviceId]);
  }

  badgeClass(verdict: string): string {
    return verdict.toLowerCase().replaceAll('_', '-');
  }
}
