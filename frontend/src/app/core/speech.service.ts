import { Injectable, NgZone, inject, signal } from '@angular/core';

/**
 * Voice input via the browser's Web Speech API (Chrome/Edge; hi-IN and en-IN
 * are both supported). No audio ever reaches our servers — recognition happens
 * in the browser, we only receive the final transcript.
 *
 * Voice matters here more than in most apps: the target citizen may be more
 * comfortable SPEAKING "मुझे छात्रवृत्ति चाहिए" than typing it.
 */
@Injectable({ providedIn: 'root' })
export class SpeechService {

  readonly listening = signal(false);
  readonly supported: boolean;

  private recognition: any = null;
  private zone = inject(NgZone);   // speech events fire outside Angular's zone

  constructor() {
    const SpeechRecognition =
      (window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition;
    this.supported = !!SpeechRecognition;
    if (this.supported) {
      this.recognition = new SpeechRecognition();
      this.recognition.interimResults = false;
      this.recognition.maxAlternatives = 1;
    }
  }

  /** Listens for one utterance and delivers the transcript. */
  listen(lang: 'en' | 'hi', onResult: (transcript: string) => void): void {
    if (!this.supported || this.listening()) return;

    this.recognition.lang = lang === 'hi' ? 'hi-IN' : 'en-IN';
    this.listening.set(true);

    this.recognition.onresult = (event: any) => this.zone.run(() => {
      const transcript = event.results[0]?.[0]?.transcript ?? '';
      if (transcript) onResult(transcript);
    });
    this.recognition.onend = () => this.zone.run(() => this.listening.set(false));
    this.recognition.onerror = () => this.zone.run(() => this.listening.set(false));

    try {
      this.recognition.start();
    } catch {
      this.listening.set(false);   // start() throws if called while already active
    }
  }

  stop(): void {
    if (this.supported) {
      try { this.recognition.stop(); } catch { /* noop */ }
    }
  }
}
