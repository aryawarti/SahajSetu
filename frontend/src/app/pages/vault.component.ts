import { SlicePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { API } from '../core/api';
import { LanguageService } from '../core/language.service';
import { VaultDocument } from '../core/models';

/**
 * The vault: upload once, reuse everywhere.
 * Upload returns immediately with PROCESSING (OCR runs async on the server);
 * this page polls a few times so the citizen sees it flip to PROCESSED live.
 */
@Component({
  selector: 'app-vault',
  standalone: true,
  imports: [FormsModule, SlicePipe],
  template: `
    <div class="container">
      <h1>{{ i18n.t('vault.title') }}</h1>
      <p class="muted">{{ i18n.t('vault.subtitle') }}</p>

      <div class="card">
        <div class="upload-row">
          <div>
            <label class="field-label">{{ i18n.t('vault.type') }}</label>
            <select [(ngModel)]="selectedType">
              @for (type of documentTypes; track type) {
                <option [value]="type">{{ type }}</option>
              }
            </select>
          </div>
          <div>
            <label class="field-label">&nbsp;</label>
            <input type="file" #fileInput accept=".png,.jpg,.jpeg,.tif,.tiff,.bmp,.txt"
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

      <div class="card">
        <button class="btn-secondary" (click)="reload()">{{ i18n.t('vault.refresh') }}</button>

        @if (documents().length === 0) {
          <p>{{ i18n.t('vault.empty') }}</p>
        } @else {
          <table class="doc-table">
            @for (doc of documents(); track doc.id) {
              <tr>
                <td><strong>{{ doc.type }}</strong></td>
                <td>{{ doc.filename }}</td>
                <td>
                  <span class="badge" [class]="doc.status.toLowerCase()">{{ doc.status }}</span>
                  @if (doc.status === 'PROCESSED') {
                    <span class="muted"> {{ (doc.confidence * 100).toFixed(0) }}%</span>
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
  `,
  styles: [`
    .upload-row { display: flex; gap: 1rem; align-items: end; flex-wrap: wrap; }
    .upload-row select { min-width: 200px; }
    .doc-table { width: 100%; border-collapse: collapse; margin-top: 1rem; }
    .doc-table td { padding: .45rem .5rem; border-bottom: 1px solid var(--border); }
  `],
})
export class VaultComponent {
  readonly i18n = inject(LanguageService);
  private http = inject(HttpClient);

  /** Types the service configs reference in requiredDocuments. */
  readonly documentTypes = ['aadhaar', 'income_proof', 'residence_proof', 'photo',
    'income_certificate', 'caste_certificate', 'marksheet', 'bank_passbook', 'admission_proof'];

  selectedType = this.documentTypes[0];
  selectedFile: File | null = null;
  documents = signal<VaultDocument[]>([]);
  busy = signal(false);
  error = signal<string | null>(null);

  ngOnInit(): void {
    this.reload();
  }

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
        // Poll a few times so the citizen sees PROCESSING → PROCESSED without clicking.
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
