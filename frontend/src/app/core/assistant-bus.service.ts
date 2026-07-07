import { Injectable, signal } from '@angular/core';

/**
 * Tiny bridge between pages and the floating assistant: any page can push a
 * question (e.g. the Home intent bar classifying free text as a QUESTION),
 * and the assistant opens and asks it. Signals keep it dependency-free.
 */
@Injectable({ providedIn: 'root' })
export class AssistantBus {

  /** Set to a question string to open the assistant and ask it; it resets to null. */
  readonly pendingQuestion = signal<string | null>(null);

  ask(question: string): void {
    this.pendingQuestion.set(question);
  }

  consume(): string | null {
    const question = this.pendingQuestion();
    this.pendingQuestion.set(null);
    return question;
  }
}
