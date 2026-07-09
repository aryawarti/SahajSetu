import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { API } from '../core/api';
import { AssistantBus } from '../core/assistant-bus.service';
import { AuthService } from '../core/auth.service';
import { LanguageService } from '../core/language.service';
import { SpeechService } from '../core/speech.service';
import { AppNotification, Application, IntentResult, ProfileField } from '../core/models';

/**
 * Home — the CitizenOS front door:
 *  - the intent bar: free text → /ai/intent → route to a service, answer a
 *    question via the assistant, or politely decline out-of-scope requests
 *  - quick actions, in-progress applications, needs-attention feed
 *  - the profile (with confirm-before-trust for low-confidence OCR fields)
 */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="container">
      <h1>{{ i18n.t('home.namaste') }}, {{ firstName() }}</h1>
      <p class="muted">{{ i18n.t('home.whatToday') }}</p>

      <!-- Intent bar: the signature "tell me your problem" entry point (type OR speak) -->
      <form class="intent-bar" (ngSubmit)="classify()">
        <button type="button" class="mic" [class.listening]="speech.listening()"
                [disabled]="!speech.supported" [title]="i18n.t('voice.tip')"
                (click)="voice()">🎤</button>
        <input [placeholder]="i18n.t('home.searchPlaceholder')" [(ngModel)]="intentText"
               name="intent" autocomplete="off" [disabled]="classifying()" />
        <button class="btn-primary" type="submit" [disabled]="classifying() || !intentText.trim()">
          {{ classifying() ? '…' : '→' }}
        </button>
      </form>
      @if (intentReply()) {
        <div class="alert info">{{ intentReply() }}</div>
      }

      <div class="quick-actions">
        <button class="qa card" routerLink="/schemes">📋 {{ i18n.t('home.findSchemes') }}</button>
        <button class="qa card" routerLink="/schemes">📄 {{ i18n.t('home.getCertificate') }}</button>
        <button class="qa card" routerLink="/vault">⬆️ {{ i18n.t('home.uploadDocument') }}</button>
      </div>

      <div class="two-col">
        <div class="card">
          <h2>{{ i18n.t('home.inProgress') }}</h2>
          @if (applications().length === 0) {
            <p class="muted">{{ i18n.t('home.noApplications') }} <a routerLink="/schemes">→</a></p>
          }
          @for (app of applications(); track app.id) {
            <a class="progress-row" routerLink="/track">
              <span>{{ app.serviceName }}</span>
              <span class="badge" [class]="badgeClass(app.status)">{{ i18n.t('status.' + app.status) }}</span>
            </a>
          }
        </div>

        <div class="card">
          <h2>{{ i18n.t('home.needsAttention') }}</h2>
          @if (attention().length === 0) {
            <p class="muted">{{ i18n.t('home.allCaughtUp') }}</p>
          }
          @for (note of attention(); track note.id) {
            <div class="alert" [class.warn]="note.type === 'DEADLINE_REMINDER'"
                 [class.info]="note.type !== 'DEADLINE_REMINDER'">
              {{ note.type === 'DEADLINE_REMINDER' ? '⚠️' : 'ℹ️' }} {{ note.message }}
            </div>
          }
        </div>
      </div>

      <!-- Profile with confirm-before-trust -->
      <div class="card">
        <h2>{{ i18n.t('dash.profile') }}</h2>
        <p class="muted">{{ i18n.t('dash.profileHint') }}</p>

        @if (fields().length === 0) {
          <p>{{ i18n.t('dash.empty') }} <a routerLink="/vault">→</a></p>
        } @else {
          <table class="profile-table">
            @for (field of fields(); track field.key) {
              <tr [class.unconfirmed]="field.needsConfirmation">
                <td class="key">{{ field.key }}</td>
                <td>
                  @if (editing() === field.key) {
                    <input [(ngModel)]="editValue" (keyup.enter)="confirm(field)" />
                  } @else {
                    {{ field.value }}
                  }
                </td>
                <td class="muted">
                  {{ field.source }} · {{ (field.confidence * 100).toFixed(0) }}%
                  @if (field.verified) { ✓ }
                </td>
                <td>
                  @if (field.needsConfirmation) {
                    @if (editing() === field.key) {
                      <button class="btn-primary" (click)="confirm(field)">{{ i18n.t('dash.save') }}</button>
                    } @else {
                      <button class="btn-secondary" (click)="startEdit(field)">{{ i18n.t('dash.confirm') }}</button>
                    }
                  }
                </td>
              </tr>
            }
          </table>
        }

        <h3 class="add-title">{{ i18n.t('dash.addField') }}</h3>
        <div class="add-row">
          <select [(ngModel)]="newKey">
            @for (key of knownKeys; track key) {
              <option [value]="key">{{ key }}</option>
            }
          </select>
          <input [placeholder]="i18n.t('dash.fieldValue')" [(ngModel)]="newValue" />
          <button class="btn-primary" (click)="addField()" [disabled]="!newValue">{{ i18n.t('dash.save') }}</button>
        </div>
        <p class="muted">e.g. state = Rajasthan, annualIncome = 180000, category = OBC, isStudent = true</p>
      </div>
    </div>
  `,
  styles: [`
    .intent-bar { display: flex; gap: .6rem; margin: .8rem 0 1.2rem; }
    .intent-bar input { font-size: 1rem; padding: .75rem .9rem; }
    .intent-bar button { font-size: 1.1rem; padding: 0 1.2rem; }
    .mic { background: var(--panel); border: 1px solid var(--border); }
    .mic.listening { background: var(--danger-soft); border-color: var(--danger); animation: pulse 1s infinite; }
    .mic:disabled { opacity: .35; }
    @keyframes pulse { 50% { filter: brightness(1.4); } }
    .quick-actions { display: flex; gap: .8rem; margin-bottom: 1rem; flex-wrap: wrap; }
    .qa { flex: 1; min-width: 160px; text-align: left; font-weight: 600; color: var(--ink);
          padding: .95rem 1rem; margin-bottom: 0; }
    .qa:hover { background: var(--card-hover); }
    .two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; margin-bottom: 1rem; }
    @media (max-width: 720px) { .two-col { grid-template-columns: 1fr; } }
    .progress-row {
      display: flex; justify-content: space-between; align-items: center;
      padding: .5rem .2rem; border-bottom: 1px solid var(--border);
      color: var(--ink); text-decoration: none;
    }
    .progress-row:hover { background: var(--card-hover); text-decoration: none; }
    .profile-table { width: 100%; border-collapse: collapse; }
    .profile-table td { padding: .45rem .5rem; border-bottom: 1px solid var(--border); }
    .profile-table .key { font-weight: 600; width: 25%; }
    tr.unconfirmed td { background: var(--warn-soft); }
    .add-title { margin-top: 1.1rem; }
    .add-row { display: flex; gap: .6rem; flex-wrap: wrap; }
    .add-row select, .add-row input { max-width: 240px; }
  `],
})
export class DashboardComponent {
  readonly i18n = inject(LanguageService);
  readonly auth = inject(AuthService);
  readonly speech = inject(SpeechService);
  private http = inject(HttpClient);
  private router = inject(Router);
  private assistantBus = inject(AssistantBus);

  fields = signal<ProfileField[]>([]);
  applications = signal<Application[]>([]);
  attention = signal<AppNotification[]>([]);
  editing = signal<string | null>(null);
  editValue = '';

  intentText = '';
  classifying = signal(false);
  intentReply = signal<string | null>(null);

  readonly knownKeys = ['name', 'fatherName', 'dob', 'address', 'state', 'annualIncome',
    'incomeSource', 'category', 'isStudent', 'courseName', 'instituteName', 'bankAccount', 'ifsc'];
  newKey = this.knownKeys[0];
  newValue = '';

  ngOnInit(): void {
    this.reload();
    this.http.get<Application[]>(`${API.application}/applications/me`)
      .subscribe({ next: apps => this.applications.set(apps.slice(0, 4)), error: () => {} });
    this.http.get<AppNotification[]>(`${API.notification}/notifications/me`)
      .subscribe({ next: notes => this.attention.set(notes.filter(n => !n.read).slice(0, 4)), error: () => {} });
  }

  /** Voice input: speak the problem instead of typing it (hi-IN / en-IN). */
  voice(): void {
    this.speech.listen(this.i18n.lang(), transcript => {
      this.intentText = transcript;
      this.classify();
    });
  }

  /** The intent bar: SERVICE → go apply; QUESTION → hand to the assistant; else show reply. */
  classify(): void {
    const text = this.intentText.trim();
    if (!text) return;
    this.classifying.set(true);
    this.intentReply.set(null);

    this.http.post<IntentResult>(`${API.ai}/ai/intent`, { question: text }).subscribe({
      next: result => {
        this.classifying.set(false);
        this.intentReply.set(result.reply);
        if (result.type === 'SERVICE' && result.serviceId) {
          setTimeout(() => this.router.navigate(['/apply', result.serviceId]), 900);
        } else if (result.type === 'QUESTION') {
          this.assistantBus.ask(text);
        }
      },
      error: () => {
        this.classifying.set(false);
        // AI down → the assistant's gated Q&A is the graceful fallback.
        this.assistantBus.ask(text);
      },
    });
  }

  reload(): void {
    this.http.get<ProfileField[]>(`${API.identity}/profile/me`)
      .subscribe(fields => this.fields.set(fields));
  }

  firstName(): string {
    return (this.auth.fullName() ?? '').split(' ')[0];
  }

  badgeClass(status: string): string {
    return status.toLowerCase().replaceAll('_', '-');
  }

  startEdit(field: ProfileField): void {
    this.editing.set(field.key);
    this.editValue = field.value;
  }

  confirm(field: ProfileField): void {
    this.http.patch(`${API.identity}/profile/confirm-field`,
      { key: field.key, value: this.editValue })
      .subscribe(() => { this.editing.set(null); this.reload(); });
  }

  addField(): void {
    this.http.put(`${API.identity}/profile/field`, { key: this.newKey, value: this.newValue })
      .subscribe(() => { this.newValue = ''; this.reload(); });
  }
}
