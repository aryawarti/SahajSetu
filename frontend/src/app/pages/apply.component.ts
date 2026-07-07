import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { API } from '../core/api';
import { LanguageService } from '../core/language.service';
import { Application, Checklist, PrefilledForm, Verdict } from '../core/models';

/**
 * The guided journey for one service (Mode 2) as a structured page:
 * stepper → verdict + explanation → checklist (with blocked-by) → pre-filled
 * form → how to submit. Tracking state comes from application-service; the
 * eligibility/checklist/form content stays config-driven from eligibility-service.
 *
 * Assist-only (spec §5.4): the last button is "I submitted it" — the citizen
 * submits on the official channel; we prepare, track and remind.
 */
@Component({
  selector: 'app-apply',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="container">
      @if (verdict(); as v) {
        <h1>{{ v.name }}</h1>

        <!-- Journey stepper -->
        <div class="mini-stepper muted">
          Eligibility › Documents › Form › Submit
        </div>

        <div class="card">
          <span class="badge" [class]="badgeClass(v.verdict)">
            {{ i18n.t('verdict.' + v.verdict) }}
          </span>
          @if (app(); as a) {
            <span class="badge" [class]="badgeClass(a.status)">{{ i18n.t('status.' + a.status) }}</span>
            @if (a.daysToDeadline !== null && a.daysToDeadline >= 0) {
              <span class="badge needs-info">⏳ {{ a.deadline }} · {{ a.daysToDeadline }} {{ i18n.t('track.days') }}</span>
            }
          }
          <p class="explanation">{{ v.explanation }}</p>
        </div>
      } @else {
        <p>{{ i18n.t('loading') }}</p>
      }

      @if (checklist(); as c) {
        <div class="card">
          <h2>{{ i18n.t('apply.checklist') }} — {{ haveCount(c) }}/{{ c.items.length }}</h2>
          <ul class="checklist">
            @for (item of c.items; track item.type) {
              <li [class.have]="item.have">
                <span class="mark">{{ item.have ? '✓' : '✗' }}</span>
                {{ item.name }}
                <span class="muted"> — {{ item.have ? i18n.t('apply.have') : i18n.t('apply.missing') }}</span>
                @if (!item.have) {
                  @if (issuerOf(item.type); as issuer) {
                    <a [routerLink]="['/apply', issuer]"> {{ i18n.t('apply.getItFirst') }}</a>
                  } @else {
                    <a routerLink="/vault"> {{ i18n.t('apply.uploadIt') }}</a>
                  }
                }
              </li>
            }
          </ul>
          @if (app()?.blockedByServiceName && !c.complete) {
            <div class="alert warn">⚠️ {{ i18n.t('track.blockedNeeds') }}
              <strong>{{ app()?.blockedByServiceName }}</strong></div>
          }
        </div>
      }

      @if (form(); as f) {
        <div class="card">
          <h2>{{ i18n.t('apply.form') }}</h2>
          <p class="muted">{{ i18n.t('apply.formHint') }}</p>

          @for (field of f.fields; track field.key) {
            <div class="form-row">
              <label class="field-label">
                {{ field.label }}
                @if (field.required) { <span class="req">*</span> }
                @if (field.fromProfile) { <span class="from-profile">{{ i18n.t('apply.fromProfile') }}</span> }
              </label>
              @if (field.type === 'textarea') {
                <textarea rows="2" [(ngModel)]="values[field.key]"></textarea>
              } @else {
                <input [type]="field.type === 'number' ? 'number' : field.type === 'date' ? 'date' : 'text'"
                       [(ngModel)]="values[field.key]" />
              }
            </div>
          }

          @if (app(); as a) {
            <button class="btn-secondary" (click)="saveForm(a)">{{ i18n.t('apply.saveForm') }}</button>
          }
        </div>

        <div class="card">
          <h2>{{ i18n.t('apply.steps') }}</h2>
          <ol>
            @for (step of f.processSteps; track step.step) {
              <li>{{ step.text }}</li>
            }
          </ol>
          <p><strong>{{ f.submissionMode }}</strong></p>
          <p class="assist-note">{{ f.submissionNote }}</p>

          @if (app(); as a) {
            @if (a.status === 'READY_TO_SUBMIT') {
              <button class="btn-primary" (click)="markSubmitted(a)">
                {{ i18n.t('apply.markSubmitted') }}
              </button>
            }
            @if (a.status !== 'PREPARING' && a.status !== 'READY_TO_SUBMIT') {
              <a routerLink="/track" class="muted">→ {{ i18n.t('nav.track') }}</a>
            }
          } @else {
            <button class="btn-primary" (click)="startTracking()">{{ i18n.t('schemes.apply') }} →</button>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .mini-stepper { margin-bottom: .7rem; font-size: .85rem; letter-spacing: .3px; }
    .explanation { white-space: pre-line; margin-top: .8rem; }
    .badge { margin-right: .5rem; }
    .checklist { list-style: none; padding: 0; }
    .checklist li { padding: .4rem 0; }
    .checklist .mark { display: inline-block; width: 1.4rem; color: var(--danger); font-weight: 700; }
    .checklist li.have .mark { color: var(--green); }
    .req { color: var(--danger); }
    .from-profile {
      margin-left: .5rem; font-size: .72rem; font-weight: 600;
      background: var(--green-soft); color: var(--green); border-radius: 999px; padding: .1rem .5rem;
    }
    .assist-note { color: var(--saffron); font-weight: 600; }
  `],
})
export class ApplyComponent {
  readonly i18n = inject(LanguageService);
  private http = inject(HttpClient);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  verdict = signal<Verdict | null>(null);
  checklist = signal<Checklist | null>(null);
  form = signal<PrefilledForm | null>(null);
  app = signal<Application | null>(null);

  values: Record<string, string> = {};
  private serviceId = '';

  ngOnInit(): void {
    // Re-run when navigating apply/x → apply/y (blocked-by links do this).
    this.route.paramMap.subscribe(params => {
      this.serviceId = params.get('serviceId')!;
      this.load();
    });
  }

  private load(): void {
    const base = `${API.eligibility}/eligibility/${this.serviceId}`;
    this.verdict.set(null); this.checklist.set(null); this.form.set(null); this.app.set(null);

    this.http.get<Verdict>(base).subscribe(v => this.verdict.set(v));
    this.http.get<Checklist>(`${base}/checklist`).subscribe(c => this.checklist.set(c));
    this.http.get<PrefilledForm>(`${base}/form`).subscribe(f => {
      this.form.set(f);
      for (const field of f.fields) {
        this.values[field.key] = field.value ?? '';
      }
      this.restoreSavedForm();
    });
    this.loadApplication();
  }

  private loadApplication(): void {
    this.http.get<Application[]>(`${API.application}/applications/me`).subscribe({
      next: apps => {
        this.app.set(apps.find(a => a.serviceId === this.serviceId) ?? null);
        this.restoreSavedForm();
      },
      error: () => {},
    });
  }

  /** Citizen's previously saved answers win over fresh profile pre-fill. */
  private restoreSavedForm(): void {
    const saved = this.app()?.formDataJson;
    if (saved && this.form()) {
      try {
        Object.assign(this.values, JSON.parse(saved));
      } catch { /* ignore corrupt saved data */ }
    }
  }

  startTracking(): void {
    this.http.post(`${API.application}/applications`, { serviceId: this.serviceId })
      .subscribe({ next: () => this.loadApplication(), error: () => this.loadApplication() });
  }

  saveForm(app: Application): void {
    this.http.put(`${API.application}/applications/${app.id}/form`,
      { formDataJson: JSON.stringify(this.values) })
      .subscribe(() => this.loadApplication());
  }

  markSubmitted(app: Application): void {
    this.http.patch(`${API.application}/applications/${app.id}/status`, { status: 'SUBMITTED' })
      .subscribe(() => this.router.navigate(['/track']));
  }

  haveCount(c: Checklist): number {
    return c.items.filter(i => i.have).length;
  }

  /** Which service issues this missing doc type? (drives the "get it first" link) */
  issuerOf(docType: string): string | null {
    const a = this.app();
    const item = a?.checklist?.find(i => i.type === docType);
    return item?.issuedByServiceId ?? null;
  }

  badgeClass(value: string): string {
    return value.toLowerCase().replaceAll('_', '-');
  }
}
