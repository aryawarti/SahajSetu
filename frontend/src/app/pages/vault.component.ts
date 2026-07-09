import { SlicePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { API } from '../core/api';
import { AuthService } from '../core/auth.service';
import { LanguageService } from '../core/language.service';
import { VaultDocument } from '../core/models';

interface DigiLockerDoc {
  type: string;
  nameEn: string;
  nameHi: string;
}

/**
 * The vault — TWO lanes into the same trusted store (spec §7.5 "two lanes"):
 *
 *  1. DigiLocker (verified): consent → issuer sends machine-readable fields.
 *     No OCR, instantly verified (source precedence: DIGILOCKER > DOCUMENT).
 *  2. Manual upload (OCR): file → async OCR → confidence-scored fields that the
 *     citizen confirms (confirm-before-trust).
 */
@Component({
  selector: 'app-vault',
  standalone: true,
  imports: [FormsModule, SlicePipe],
  template: `
    <div class="container">
      <h1>{{ i18n.t('vault.title') }}</h1>
      <p class="muted">{{ i18n.t('vault.subtitle') }}</p>

      <!-- Lane 1: DigiLocker (verified) -->
      <div class="card digilocker">
        <div class="dl-head">
          <div>
            <h2>🔐 {{ i18n.t('vault.digilocker.title') }}</h2>
            <p class="muted">{{ i18n.t('vault.digilocker.hint') }}</p>
          </div>
          <button class="btn-primary" (click)="openConsent()">{{ i18n.t('vault.digilocker.connect') }}</button>
        </div>
      </div>

      <!-- Lane 2: manual upload + OCR -->
      <div class="card">
        <h2>⬆️ {{ i18n.t('vault.uploadTitle') }}</h2>
        <div class="upload-row">
          <div>
            <label class="field-label">{{ i18n.t('vault.type') }}</label>
            <select [(ngModel)]="selectedType">
              @for (type of documentTypes; track type) {
                <option [value]="type">{{ i18n.t('doctype.' + type) }}</option>
              }
            </select>
          </div>
          <div>
            <label class="field-label">&nbsp;</label>
            <input type="file" accept=".png,.jpg,.jpeg,.tif,.tiff,.bmp,.txt"
                   (change)="onFileSelected($event)" />
          </div>
          <div>
            <label class="field-label">&nbsp;</label>
            <button class="btn-primary" (click)="upload()" [disabled]="!selectedFile || busy()">
              {{ i18n.t('vault.upload') }}
            </button>
          </div>
        </div>
        @if (error()) { <p class="error-text">{{ error() }}</p> }
      </div>

      <!-- The vault contents -->
      <div class="card">
        <button class="btn-secondary" (click)="reload()">{{ i18n.t('vault.refresh') }}</button>

        @if (documents().length === 0) {
          <p>{{ i18n.t('vault.empty') }}</p>
        } @else {
          <table class="doc-table">
            @for (doc of documents(); track doc.id) {
              <tr>
                <td><strong>{{ i18n.t('doctype.' + doc.type) }}</strong></td>
                <td class="muted">{{ doc.filename }}</td>
                <td>
                  @if (doc.source === 'DIGILOCKER') {
                    <span class="badge completed">DigiLocker ✓</span>
                  } @else {
                    <span class="badge" [class]="doc.status.toLowerCase()">{{ doc.status }}</span>
                    @if (doc.status === 'PROCESSED') {
                      <span class="muted"> {{ (doc.confidence * 100).toFixed(0) }}%</span>
                    }
                  }
                  @if (doc.failureReason) {
                    <span class="error-text"> {{ doc.failureReason }}</span>
                  }
                </td>
                <td class="muted">{{ doc.uploadedAt | slice:0:10 }}</td>
              </tr>
            }
          </table>
        }
      </div>
    </div>

    <!-- Simulated DigiLocker consent (in production this is DigiLocker's own page) -->
    @if (consentOpen()) {
      <div class="overlay" (click)="consentOpen.set(false)">
        <div class="consent card" (click)="$event.stopPropagation()">
          <h2>🔐 {{ i18n.t('vault.digilocker.consentTitle') }}</h2>
          <p class="muted">{{ i18n.t('vault.digilocker.consentText') }}</p>

          @for (doc of available(); track doc.type) {
            <label class="consent-row">
              <input type="checkbox" [checked]="selected().has(doc.type)"
                     (change)="toggleSelect(doc.type)" />
              {{ i18n.lang() === 'hi' ? doc.nameHi : doc.nameEn }}
            </label>
          }

          <div class="consent-actions">
            <button class="btn-secondary" (click)="consentOpen.set(false)">
              {{ i18n.t('vault.digilocker.deny') }}
            </button>
            <button class="btn-primary" (click)="fetchFromDigiLocker()"
                    [disabled]="selected().size === 0 || busy()">
              {{ busy() ? '…' : i18n.t('vault.digilocker.allow') }}
            </button>
          </div>
        </div>
      </div>
    }
  `,
  styles: [`
    .digilocker { border-color: #2c5c3f; background: linear-gradient(160deg, var(--card), #17251d); }
    .dl-head { display: flex; align-items: center; gap: 1rem; justify-content: space-between; flex-wrap: wrap; }
    .upload-row { display: flex; gap: 1rem; align-items: end; flex-wrap: wrap; }
    .upload-row select { min-width: 220px; }
    .doc-table { width: 100%; border-collapse: collapse; margin-top: 1rem; }
    .doc-table td { padding: .45rem .5rem; border-bottom: 1px solid var(--border); }
    .overlay {
      position: fixed; inset: 0; background: rgba(0,0,0,.55); z-index: 100;
      display: flex; align-items: center; justify-content: center;
    }
    .consent { width: min(440px, 92vw); }
    .consent-row { display: flex; gap: .6rem; align-items: center; padding: .45rem 0; cursor: pointer; }
    .consent-row input { width: auto; }
    .consent-actions { display: flex; gap: .6rem; justify-content: flex-end; margin-top: 1rem; }
  `],
})
export class VaultComponent {
  readonly i18n = inject(LanguageService);
  private http = inject(HttpClient);
  private auth = inject(AuthService);

  readonly documentTypes = ['aadhaar', 'income_proof', 'residence_proof', 'photo',
    'income_certificate', 'caste_certificate', 'marksheet', 'bank_passbook', 'admission_proof'];

  selectedType = this.documentTypes[0];
  selectedFile: File | null = null;
  documents = signal<VaultDocument[]>([]);
  busy = signal(false);
  error = signal<string | null>(null);

  consentOpen = signal(false);
  available = signal<DigiLockerDoc[]>([]);
  selected = signal<Set<string>>(new Set());

  ngOnInit(): void {
    this.reload();
  }

  // ---------- DigiLocker lane ----------

  openConsent(): void {
    this.http.get<DigiLockerDoc[]>(`${API.document}/documents/digilocker/available`)
      .subscribe(docs => {
        this.available.set(docs);
        this.selected.set(new Set(docs.map(d => d.type)));   // pre-check all
        this.consentOpen.set(true);
      });
  }

  toggleSelect(type: string): void {
    this.selected.update(set => {
      const next = new Set(set);
      next.has(type) ? next.delete(type) : next.add(type);
      return next;
    });
  }

  fetchFromDigiLocker(): void {
    this.busy.set(true);
    this.http.post(`${API.document}/documents/digilocker/fetch`, {
      types: [...this.selected()],
      citizenName: this.auth.fullName(),
    }).subscribe({
      next: () => {
        this.busy.set(false);
        this.consentOpen.set(false);
        this.reload();
      },
      error: () => {
        this.busy.set(false);
        this.error.set('DigiLocker fetch failed — please try again.');
        this.consentOpen.set(false);
      },
    });
  }

  // ---------- OCR lane ----------

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile = input.files?.[0] ?? null;
  }

  upload(): void {
    if (!this.selectedFile) return;
    this.busy.set(true);
    this.error.set(null);

    const form = new FormData();
    form.append('type', this.selectedType);
    form.append('file', this.selectedFile);

    this.http.post(`${API.document}/documents/upload`, form).subscribe({
      next: () => {
        this.busy.set(false);
        this.selectedFile = null;
        this.reload();
        this.pollStatus(5);
      },
      error: err => {
        this.busy.set(false);
        this.error.set(err?.error?.message ?? 'Upload failed — please try again.');
      },
    });
  }

  reload(): void {
    this.http.get<VaultDocument[]>(`${API.document}/documents`)
      .subscribe(docs => this.documents.set(docs));
  }

  private pollStatus(remaining: number): void {
    if (remaining <= 0) return;
    setTimeout(() => {
      this.reload();
      if (this.documents().some(d => d.status === 'PROCESSING')) {
        this.pollStatus(remaining - 1);
      }
    }, 2000);
  }
}
