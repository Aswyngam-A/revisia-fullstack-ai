import { Injectable, inject, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { API_URL } from '../api/api-url';
import { readSse } from '../api/sse';
import { AuthService } from '../auth/auth.service';

interface QuizEvent {
  quizId: number;
  status: 'DRAFT' | 'FAILED';
}

/**
 * Listens to the teacher's SSE stream (GET /api/quizzes/notifications) and shows a snackbar when a quiz
 * generation ends. It is a root service, not part of a page: changing page does not stop it.
 *
 * The stream is read with fetch() and readSse (core/api/sse.ts): EventSource cannot send the JWT.
 */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private auth = inject(AuthService);
  private snackBar = inject(MatSnackBar);
  private router = inject(Router);

  private abort: AbortController | null = null;

  /** The last notification received: screens (like "Mes quiz") watch it to refresh themselves. */
  readonly lastEvent = signal<QuizEvent | null>(null);

  /** Opens the stream (does nothing if already open). Called when a teacher is logged in. */
  start() {
    if (this.abort) return;
    this.abort = new AbortController();
    this.listen(this.abort);
  }

  /** Closes the stream (logout). */
  stop() {
    this.abort?.abort();
    this.abort = null;
  }

  private async listen(controller: AbortController) {
    while (!controller.signal.aborted) {
      try {
        const response = await fetch(`${API_URL}/api/quizzes/notifications`, {
          headers: { Authorization: `Bearer ${this.auth.token()}`, Accept: 'text/event-stream' },
          signal: controller.signal,
        });
        if (!response.ok || !response.body) throw new Error(`HTTP ${response.status}`);
        await readSse(response.body, (name, data) => this.handle(name, data));
      } catch {
        // network cut, server restarted or the 30 min SSE timeout: wait a bit, then reconnect
      }
      if (!controller.signal.aborted) {
        await new Promise((resolve) => setTimeout(resolve, 3000));
      }
    }
  }

  private handle(name: string, data: string) {
    if (name !== 'quiz' || !data) return; // "connected" is only a hello
    this.show(JSON.parse(data) as QuizEvent);
  }

  private show(event: QuizEvent) {
    this.lastEvent.set(event);
    if (event.status === 'DRAFT') {
      const ref = this.snackBar.open('Votre brouillon de quiz est prêt.', 'Relire', { duration: 15000 });
      ref.onAction().subscribe(() => this.router.navigate(['/teacher/quizzes', event.quizId]));
    } else {
      const ref = this.snackBar.open('La génération du quiz a échoué.', 'Voir', { duration: 15000 });
      ref.onAction().subscribe(() => this.router.navigate(['/teacher/quizzes', event.quizId]));
    }
  }
}
