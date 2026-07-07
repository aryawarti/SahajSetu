import { HttpClient } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { API } from '../core/api';
import { LanguageService } from '../core/language.service';
import { AppNotification, Application, TimelineEntry } from '../core/models';

/**
 * Track — "how are MY applications going?" (Mode 2, owned by application-service).
 *
 * Shows per application: status timeline, deadline countdown, blocked-by banner
 * ("needs Income Certificate first"), and citizen-reported transitions
 * (assist-only: WE never submit; the citizen tells us what happened at the
 * official portal). Below: the notification feed from notification-service.
 */
@Component({
  selector: 'app-track',
  standalone: true,
  imports: [RouterLink, DatePipe],
  template: `
    <div class="container">
      <h1>{{ i18n.t('track.title') }}</h1>

      @if (applications().length === 0) {
        <div class="card"><p class="muted">{{ i18n.t('track.empty') }}
          <a routerLink="/schemes">→</a></p></div>
      }

      @for (app of applications(); track app.id) {
        <div class="card">
          <div class="head">
            <h2>{{ app.serviceName }}</h2>
            <span class="badge" [class]="badgeClass(app.status)">{{ i18n.t('status.' + app.status) }}</span>
            @if (app.daysToDeadline !== null && app.daysToDeadline >= 0 && !isDone(app)) {
              <span class="badge" [class.needs-info]="app.daysToDeadline <= 7">
                ⏳ {{ i18n.t('track.deadline') }} {{ app.deadline }} · {{ app.daysToDeadline }} {{ i18n.t('track.days') }}
              </span>
            }
          </div>

          @if (app.blockedByServiceName && app.status === 'PREPARING') {
            <div class="alert warn">
              ⚠️ {{ i18n.t('track.blockedNeeds') }} <strong>{{ app.blockedByServiceName }}</strong>
              — <a [routerLink]="['/apply', app.blockedByServiceId]">{{ i18n.t('apply.getItFirst') }}</a>
            </div>
          }

          <!-- Status stepper -->
          <div class="stepper">
            @for (step of steps; track step; let i = $index) {
              <div class="step" [class.done]="stepIndex(app.status) > i"
                   [class.current]="stepIndex(app.status) === i"
                   [class.rejected]="app.status === 'REJECTED' && i === 3">
                <span class="dot">{{ stepIndex(app.status) > i ? '✓' : i + 1 }}</span>
                <span class="label">{{ i18n.t('status.' + step) }}</span>
              </div>
              @if (i < steps.length - 1) { <div class="bar" [class.done]="stepIndex(app.status) > i"></div> }
            }
          </div>

          <!-- Citizen-reported transitions (assist-only) -->
          <div class="actions">
            @if (app.status === 'READY_TO_SUBMIT') {
              <a class="btn-secondary as-btn" [routerLink]="['/apply', app.serviceId]">📄 {{ i18n.t('apply.form') }}</a>
              <button class="btn-primary" (click)="move(app, 'SUBMITTED')">{{ i18n.t('apply.markSubmitted') }}</button>
            }
            @if (app.status === 'SUBMITTED') {
              <button class="btn-secondary" (click)="move(app, 'UNDER_REVIEW')">{{ i18n.t('track.markUnderReview') }}</button>
            }
            @if (app.status === 'UNDER_REVIEW') {
              <button class="btn-primary" (click)="move(app, 'COMPLETED')">{{ i18n.t('track.markCompleted') }}</button>
              <button class="btn-secondary" (click)="move(app, 'REJECTED')">{{ i18n.t('track.markRejected') }}</button>
            }
          </div>

          <details>
            <summary>{{ i18n.t('track.timeline') }}</summary>
            <ul class="timeline">
              @for (entry of timelines()[app.id] ?? []; track entry.at) {
                <li>
                  <span class="muted">{{ entry.at | date:'d MMM, HH:mm' }}</span>
                  → {{ i18n.t('status.' + entry.toStatus) }}
                </li>
              }
            </ul>
          </details>
        </div>
      }

      <div class="card">
        <h2>{{ i18n.t('track.notifications') }}</h2>
        @for (note of notifications(); track note.id) {
          <div class="note" [class.unread]="!note.read" (click)="markRead(note)">
            <span>{{ icon(note.type) }} {{ note.message }}</span>
            <span class="muted">{{ note.createdAt | date:'d MMM, HH:mm' }}</span>
          </div>
        } @empty {
          <p class="muted">—</p>
        }
      </div>
    </div>
  `,
  styles: [`
    .head { display: flex; align-items: center; gap: .8rem; flex-wrap: wrap; margin-bottom: .4rem; }
    .stepper { display: flex; align-items: center; margin: 1rem 0; flex-wrap: wrap; row-gap: .6rem; }
    .step { display: flex; align-items: center; gap: .4rem; }
    .dot {
      width: 26px; height: 26px; border-radius: 50%;
      display: inline-flex; align-items: center; justify-content: center;
      background: var(--panel); border: 1px solid var(--border);
      font-size: .78rem; font-weight: 700; color: var(--muted);
    }
    .step.done .dot { background: var(--green-soft); color: var(--green); border-color: var(--green); }
    .step.current .dot { background: var(--saffron); color: #14100a; border-color: var(--saffron); }
    .step.rejected .dot { background: var(--danger-soft); color: var(--danger); border-color: var(--danger); }
    .label { font-size: .8rem; color: var(--muted); }
    .step.current .label { color: var(--ink); font-weight: 600; }
    .bar { flex: 1; min-width: 18px; height: 2px; background: var(--border); margin: 0 .5rem; }
    .bar.done { background: var(--green); }
    .actions { display: flex; gap: .6rem; flex-wrap: wrap; margin-bottom: .6rem; }
    .as-btn { display: inline-flex; align-items: center; text-decoration: none; }
    details summary { cursor: pointer; color: var(--blue); font-size: .9rem; }
    .timeline { margin: .5rem 0 0; padding-left: 1.1rem; }
    .note {
      display: flex; justify-content: space-between; gap: 1rem;
      padding: .55rem .4rem; border-bottom: 1px solid var(--border);
      cursor: pointer; font-size: .92rem;
    }
    .note.unread { background: var(--blue-soft); border-radius: 6px; }
  `],
})
export class TrackComponent {
  readonly i18n = inject(LanguageService);
  private http = inject(HttpClient);

  readonly steps = ['PREPARING', 'READY_TO_SUBMIT', 'SUBMITTED', 'UNDER_REVIEW', 'COMPLETED'];

  applications = signal<Application[]>([]);
  timelines = signal<Record<string, TimelineEntry[]>>({});
  notifications = signal<AppNotification[]>([]);

  ngOnInit(): void {
    this.reload();
  }

  reload(): void {
    this.http.get<Application[]>(`${API.application}/applications/me`).subscribe(apps => {
      this.applications.set(apps);
      for (const app of apps) {
        this.http.get<TimelineEntry[]>(`${API.application}/applications/${app.id}/timeline`)
          .subscribe(t => this.timelines.update(m => ({ ...m, [app.id]: t })));
      }
    });
    this.http.get<AppNotification[]>(`${API.notification}/notifications/me`)
      .subscribe({ next: notes => this.notifications.set(notes), error: () => {} });
  }

  move(app: Application, status: string): void {
    this.http.patch(`${API.application}/applications/${app.id}/status`, { status })
      .subscribe(() => this.reload());
  }

  markRead(note: AppNotification): void {
    if (note.read) return;
    this.http.patch(`${API.notification}/notifications/${note.id}/read`, {})
      .subscribe(() => this.reload());
  }

  stepIndex(status: string): number {
    const index = this.steps.indexOf(status);
    if (status === 'COMPLETED') return this.steps.length;      // everything done
    if (status === 'REJECTED') return 3;                       // fell at review
    return index;
  }

  isDone(app: Application): boolean {
    return app.status === 'COMPLETED' || app.status === 'REJECTED';
  }

  badgeClass(status: string): string {
    return status.toLowerCase().replaceAll('_', '-');
  }

  icon(type: string): string {
    return type === 'DEADLINE_REMINDER' ? '⚠️' : type === 'STATUS_CHANGED' ? '🔄' : '📄';
  }
}
