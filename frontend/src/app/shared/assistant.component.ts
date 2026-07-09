import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { API } from '../core/api';
import { AssistantBus } from '../core/assistant-bus.service';
import { LanguageService } from '../core/language.service';
import { SpeechService } from '../core/speech.service';
import { AssistantAnswer } from '../core/models';

interface ChatMessage {
  role: 'citizen' | 'assistant';
  text: string;
  grounded?: boolean;
}

/**
 * The floating assistant (Mode 1): stateless Q&A grounded in the corpus.
 * Rendered on every page from the app shell; pages can push questions in via
 * the AssistantBus (e.g. the Home intent bar). Voice input via SpeechService.
 *
 * When the backend declines (retrieval-confidence gating), it's shown honestly
 * with a distinct style — the refusal is a feature, not an error.
 */
@Component({
  selector: 'app-assistant',
  standalone: true,
  imports: [FormsModule],
  template: `
    @if (open()) {
      <div class="panel">
        <div class="panel-head">
          <div class="head-title">
            <span class="head-logo">से</span>
            <div>
              <strong>{{ i18n.t('assistant.title') }}</strong>
              <div class="head-sub">{{ i18n.t('assistant.grounded') }}</div>
            </div>
          </div>
          <button class="close" (click)="open.set(false)">✕</button>
        </div>

        <div class="messages" #scrollBox>
          <!-- Welcome + suggestions -->
          <div class="msg">
            <p>{{ i18n.t('assistant.welcome') }}</p>
          </div>
          @if (messages().length === 0) {
            <div class="suggestions">
              <span class="muted">{{ i18n.t('assistant.tryAsking') }}</span>
              @for (key of ['assistant.sg1', 'assistant.sg2', 'assistant.sg3']; track key) {
                <button class="suggestion" (click)="askText(i18n.t(key))">{{ i18n.t(key) }}</button>
              }
            </div>
          }

          @for (message of messages(); track $index) {
            <div class="msg" [class.citizen]="message.role === 'citizen'">
              <p>{{ message.text }}</p>
              @if (message.role === 'assistant' && message.grounded !== undefined) {
                <span class="ground-note" [class.declined]="!message.grounded">
                  {{ message.grounded ? '✔ ' + i18n.t('assistant.grounded') : '⚠ ' + i18n.t('assistant.declined') }}
                </span>
              }
            </div>
          }

          @if (busy()) {
            <div class="msg typing">
              <p><span class="dot"></span><span class="dot"></span><span class="dot"></span>
                 <span class="muted"> {{ i18n.t('assistant.thinking') }}</span></p>
            </div>
          }
        </div>

        <form class="ask-row" (ngSubmit)="ask()">
          <button type="button" class="mic" [class.listening]="speech.listening()"
                  [disabled]="!speech.supported" [title]="i18n.t('voice.tip')"
                  (click)="voice()">🎤</button>
          <input [placeholder]="i18n.t('assistant.placeholder')" [(ngModel)]="question"
                 name="question" autocomplete="off" />
          <button class="btn-primary" type="submit" [disabled]="busy() || !question.trim()">
            {{ i18n.t('assistant.send') }}
          </button>
        </form>
      </div>
    }

    <button class="fab" (click)="open.set(!open())" title="{{ i18n.t('assistant.title') }}">
      {{ open() ? '✕' : '💬' }}
    </button>
  `,
  styles: [`
    .fab {
      position: fixed; right: 1.4rem; bottom: 1.4rem; z-index: 50;
      width: 3.5rem; height: 3.5rem; border-radius: 50%;
      background: var(--saffron); color: #14100a; font-size: 1.35rem;
      box-shadow: 0 6px 20px rgba(0,0,0,.45);
    }
    .panel {
      position: fixed; right: 1.4rem; bottom: 5.6rem; z-index: 50;
      width: min(400px, calc(100vw - 2rem)); height: min(560px, calc(100vh - 8rem));
      display: flex; flex-direction: column;
      background: var(--card); border: 1px solid var(--border); border-radius: 14px;
      box-shadow: 0 14px 44px rgba(0,0,0,.5); overflow: hidden;
    }
    .panel-head {
      display: flex; justify-content: space-between; align-items: center;
      background: var(--panel); border-bottom: 1px solid var(--border);
      padding: .7rem .9rem;
    }
    .head-title { display: flex; gap: .6rem; align-items: center; }
    .head-logo {
      width: 32px; height: 32px; border-radius: 8px; background: var(--saffron);
      color: #14100a; display: flex; align-items: center; justify-content: center;
      font-weight: 700;
    }
    .head-sub { font-size: .68rem; color: var(--muted); }
    .panel-head .close { background: none; color: var(--muted); padding: 0; font-size: 1rem; }
    .messages { flex: 1; overflow-y: auto; padding: .9rem; }
    .msg { margin-bottom: .75rem; }
    .msg p {
      display: inline-block; margin: 0; padding: .55rem .75rem; border-radius: 12px;
      background: var(--panel); max-width: 94%; white-space: pre-line; font-size: .93rem;
    }
    .msg.citizen { text-align: right; }
    .msg.citizen p { background: var(--blue-soft); }
    .ground-note { display: block; font-size: .7rem; color: var(--green); margin-top: .18rem; }
    .ground-note.declined { color: var(--warn); }
    .suggestions { display: flex; flex-direction: column; gap: .4rem; align-items: flex-start; margin: .3rem 0 .8rem; }
    .suggestion {
      background: var(--blue-soft); color: var(--blue); border: 1px solid var(--border);
      border-radius: 999px; padding: .35rem .8rem; font-size: .82rem; text-align: left;
    }
    .suggestion:hover { filter: brightness(1.15); }
    .typing .dot {
      display: inline-block; width: 6px; height: 6px; border-radius: 50%;
      background: var(--muted); margin-right: 3px; animation: blink 1.2s infinite;
    }
    .typing .dot:nth-child(2) { animation-delay: .2s; }
    .typing .dot:nth-child(3) { animation-delay: .4s; }
    @keyframes blink { 0%, 80%, 100% { opacity: .25; } 40% { opacity: 1; } }
    .ask-row { display: flex; gap: .5rem; padding: .6rem; border-top: 1px solid var(--border); }
    .mic { background: var(--panel); border: 1px solid var(--border); padding: 0 .7rem; }
    .mic.listening { background: var(--danger-soft); border-color: var(--danger); animation: pulse 1s infinite; }
    .mic:disabled { opacity: .35; }
    @keyframes pulse { 50% { filter: brightness(1.4); } }
  `],
})
export class AssistantComponent {
  readonly i18n = inject(LanguageService);
  readonly speech = inject(SpeechService);
  private http = inject(HttpClient);
  private bus = inject(AssistantBus);

  open = signal(false);
  busy = signal(false);
  messages = signal<ChatMessage[]>([]);
  question = '';

  constructor() {
    // Pages (e.g. the Home intent bar) can push a question here — open and ask it.
    // allowSignalWrites: consuming the bus and appending messages write to signals.
    effect(() => {
      if (this.bus.pendingQuestion()) {
        const text = this.bus.consume();
        if (text) {
          this.open.set(true);
          this.askText(text);
        }
      }
    }, { allowSignalWrites: true });
  }

  voice(): void {
    this.speech.listen(this.i18n.lang(), transcript => {
      this.question = transcript;
      this.ask();
    });
  }

  askText(text: string): void {
    this.question = text;
    this.ask();
  }

  ask(): void {
    const text = this.question.trim();
    if (!text || this.busy()) return;

    this.messages.update(m => [...m, { role: 'citizen', text }]);
    this.question = '';
    this.busy.set(true);

    this.http.post<AssistantAnswer>(`${API.ai}/ai/ask`, { question: text }).subscribe({
      next: res => {
        this.busy.set(false);
        this.messages.update(m => [...m,
          { role: 'assistant', text: res.answer, grounded: res.grounded }]);
      },
      error: () => {
        this.busy.set(false);
        this.messages.update(m => [...m,
          { role: 'assistant', text: this.i18n.t('assistant.error') }]);
      },
    });
  }
}
