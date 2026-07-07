import { HttpClient } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { API } from '../core/api';
import { AssistantBus } from '../core/assistant-bus.service';
import { LanguageService } from '../core/language.service';
import { AssistantAnswer } from '../core/models';

interface ChatMessage {
  role: 'citizen' | 'assistant';
  text: string;
  grounded?: boolean;
}

/**
 * The floating assistant (Mode 1, spec §7.5): stateless Q&A grounded in the corpus.
 * Rendered on every page from the app shell. Each question is independent — the
 * stateful guided journey lives on the Apply pages, not in this chat.
 *
 * When the backend declines (retrieval-confidence gating), we show that honestly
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
          <strong>{{ i18n.t('assistant.title') }}</strong>
          <button class="close" (click)="open.set(false)">✕</button>
        </div>

        <div class="messages">
          @for (message of messages(); track $index) {
            <div class="msg" [class.citizen]="message.role === 'citizen'">
              <p>{{ message.text }}</p>
              @if (message.role === 'assistant' && message.grounded !== undefined) {
                <span class="ground-note" [class.declined]="!message.grounded">
                  {{ message.grounded ? i18n.t('assistant.grounded') : i18n.t('assistant.declined') }}
                </span>
              }
            </div>
          }
          @if (busy()) { <div class="msg"><p>…</p></div> }
        </div>

        <form class="ask-row" (ngSubmit)="ask()">
          <input [placeholder]="i18n.t('assistant.placeholder')" [(ngModel)]="question"
                 name="question" autocomplete="off" />
          <button class="btn-primary" type="submit" [disabled]="busy() || !question.trim()">
            {{ i18n.t('assistant.send') }}
          </button>
        </form>
      </div>
    }

    <button class="fab" (click)="open.set(!open())" title="{{ i18n.t('assistant.title') }}">
      {{ open() ? '✕' : '❓' }}
    </button>
  `,
  styles: [`
    .fab {
      position: fixed; right: 1.4rem; bottom: 1.4rem; z-index: 50;
      width: 3.4rem; height: 3.4rem; border-radius: 50%;
      background: var(--saffron); color: #fff; font-size: 1.3rem;
      box-shadow: 0 4px 14px rgba(0,0,0,.25);
    }
    .panel {
      position: fixed; right: 1.4rem; bottom: 5.4rem; z-index: 50;
      width: 340px; max-height: 480px; display: flex; flex-direction: column;
      background: #fff; border: 1px solid var(--border); border-radius: 12px;
      box-shadow: 0 8px 30px rgba(0,0,0,.18); overflow: hidden;
    }
    .panel-head {
      display: flex; justify-content: space-between; align-items: center;
      background: var(--navy); color: #fff; padding: .6rem .9rem;
    }
    .panel-head .close { background: none; color: #fff; padding: 0; }
    .messages { flex: 1; overflow-y: auto; padding: .8rem; }
    .msg { margin-bottom: .7rem; }
    .msg p {
      display: inline-block; margin: 0; padding: .5rem .7rem; border-radius: 10px;
      background: var(--bg); max-width: 92%; white-space: pre-line;
    }
    .msg.citizen { text-align: right; }
    .msg.citizen p { background: #eaf1fb; }
    .ground-note { display: block; font-size: .7rem; color: var(--green); margin-top: .15rem; }
    .ground-note.declined { color: var(--warn); }
    .ask-row { display: flex; gap: .5rem; padding: .6rem; border-top: 1px solid var(--border); }
  `],
})
export class AssistantComponent {
  readonly i18n = inject(LanguageService);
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
          this.question = text;
          this.ask();
        }
      }
    }, { allowSignalWrites: true });
  }

  ask(): void {
    const text = this.question.trim();
    if (!text) return;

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
          { role: 'assistant', text: 'The assistant is unavailable right now — please try again shortly.' }]);
      },
    });
  }
}
