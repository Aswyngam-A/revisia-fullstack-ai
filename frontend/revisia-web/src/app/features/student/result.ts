import { CUSTOM_ELEMENTS_SCHEMA, Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { API_URL } from '../../core/api/api-url';
import { GraphqlService } from '../../core/api/graphql.service';
import { readSse } from '../../core/api/sse';
import { AuthService } from '../../core/auth/auth.service';
import { AttemptResult } from '../../shared/attempt-result';
import { CardQuestion } from '../../shared/web-components/rv-question-card';

const QUIZ = `query($id: ID!) { quiz(id: $id) { title questions { id text choices { id text } } } }`;

interface ResultItem {
  question: CardQuestion; // text + choices (from quiz-service) with the explanation (from the attempt)
  chosenChoiceId: number | null;
  correctChoiceId: number;
  correct: boolean;
}

/** Student step 4: the score and the correction of each question. */
@Component({
  selector: 'app-result',
  schemas: [CUSTOM_ELEMENTS_SCHEMA], // for the web components <rv-score> and <rv-question-card>
  imports: [RouterLink, MatButtonModule, MatCardModule, MatProgressSpinnerModule],
  template: `
    <div class="page narrow">
      <a class="back-link" routerLink="/student"><span class="material-symbols-outlined">arrow_back</span> Quiz disponibles</a>

      @if (!result) {
        <div class="state-box">
          <span class="material-symbols-outlined">assignment</span>
          <p>Aucun résultat à afficher. Passez un quiz pour voir votre correction.</p>
          <a mat-flat-button routerLink="/student">Voir les quiz</a>
        </div>
      } @else {
        <div class="page-header"><h1>{{ title() }}</h1></div>
        <mat-card appearance="outlined" class="hero">
          <rv-score [score]="result.score" [max]="result.maxScore"></rv-score>
          <p class="verdict">{{ verdict() }}</p>
          <div class="actions">
            <a mat-stroked-button routerLink="/student">Autres quiz</a>
            <a mat-flat-button [routerLink]="['/student/quizzes', result.quizId]">Refaire ce quiz</a>
          </div>
        </mat-card>

        @if (error()) {
          <div class="state-box error"><span class="material-symbols-outlined">error</span><p>{{ error() }}</p></div>
        } @else if (items().length === 0) {
          <div class="state-box"><mat-spinner diameter="36" /><p>Chargement de la correction…</p></div>
        }

        @for (item of items(); track item.question.id; let i = $index) {
          <div class="item">
            <rv-question-card mode="result" [index]="i + 1" [question]="item.question"
                              [chosenChoiceId]="item.chosenChoiceId" [correctChoiceId]="item.correctChoiceId">
            </rv-question-card>

            <!-- only a MISSED question can be explained (the server refuses the others) -->
            @if (!item.correct) {
              @if (explanations()[item.question.id]; as ex) {
                @if (ex.text) {
                  <rv-streaming-text [text]="ex.text"></rv-streaming-text>
                }
                @if (ex.error) {
                  <p class="error">{{ ex.error }}</p>
                }
              }
              <button mat-stroked-button (click)="explain(item)" [disabled]="explanations()[item.question.id]?.loading">
                <span class="material-symbols-outlined">auto_awesome</span>
                {{ explanations()[item.question.id]?.loading ? 'Explication en cours…' : 'Expliquer' }}
              </button>
            }
          </div>
        }
      }
    </div>
  `,
  styles: `
    .narrow { max-width: 780px; }
    .hero { display: flex; flex-direction: column; align-items: center; gap: 12px; padding: 24px 16px; margin-bottom: 24px; text-align: center; }
    .verdict { margin: 0; font: var(--mat-sys-title-medium); }
    .actions { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; }
    .item { margin-bottom: 16px; display: flex; flex-direction: column; gap: 10px; align-items: flex-start; }
    .item rv-question-card, .item rv-streaming-text { align-self: stretch; }
    .item button .material-symbols-outlined { font-size: 20px; margin-right: 6px; vertical-align: middle; }
    .error { color: var(--mat-sys-error); margin: 0; }
  `,
})
export class Result implements OnInit, OnDestroy {
  private graphql = inject(GraphqlService);
  private auth = inject(AuthService);
  private abort = new AbortController(); // stops the open streams when the student leaves the page

  // The server answer was put in the navigation state by the take-quiz page (history.state also
  // survives a page refresh). Without it (address typed by hand) there is nothing to show.
  result: AttemptResult | undefined = history.state?.result;

  title = signal('');
  items = signal<ResultItem[]>([]);
  error = signal('');
  // per question id: the explanation received so far, and its state
  explanations = signal<Record<string, { text: string; loading: boolean; error: string }>>({});

  // a short sentence under the score; the thresholds are only a presentation choice
  verdict() {
    const r = this.result;
    if (!r || r.maxScore === 0) return '';
    const ratio = r.score / r.maxScore;
    return ratio >= 0.8 ? 'Excellent travail !' : ratio >= 0.5 ? 'Bien joué, continuez !' : 'À retravailler : relisez les explications.';
  }

  ngOnInit() {
    const result = this.result;
    if (!result) return;
    // the attempt answer has no choice texts: we ask the quiz again (published, so a student may)
    this.graphql
      .request<{ quiz: { title: string; questions: CardQuestion[] } | null }>('/api/quizzes/graphql', QUIZ, { id: result.quizId })
      .subscribe({
        next: ({ quiz }) => {
          this.title.set(quiz?.title ?? '');
          this.items.set(
            result.questions.map((r) => {
              const q = quiz?.questions.find((x) => String(x.id) === String(r.questionId));
              return {
                question: { id: r.questionId, text: r.text, choices: q?.choices ?? [], explanation: r.explanation },
                chosenChoiceId: r.chosenChoiceId,
                correctChoiceId: r.correctChoiceId,
                correct: r.correct,
              };
            }),
          );
        },
        error: (err) => this.error.set(err.message || 'Impossible de charger la correction.'),
      });
  }

  ngOnDestroy() {
    this.abort.abort();
  }

  /** Streams the AI explanation of a missed question: GET .../explanation (SSE) through the gateway. */
  async explain(item: ResultItem) {
    const key = String(item.question.id);
    this.setExplanation(key, { text: '', loading: true, error: '' });
    try {
      const response = await fetch(
        `${API_URL}/api/attempts/${this.result!.attemptId}/questions/${key}/explanation`,
        { headers: { Authorization: `Bearer ${this.auth.token()}`, Accept: 'text/event-stream' }, signal: this.abort.signal },
      );
      if (!response.ok || !response.body) {
        // refused BEFORE the stream starts (not your attempt, question not missed...): a normal HTTP error
        throw new Error(response.status === 401 ? 'Session expirée.' : 'Explication indisponible pour cette question.');
      }
      let text = '';
      await readSse(response.body, (name, data) => {
        if (name === 'chunk') {
          text += (JSON.parse(data) as { text: string }).text; // the chunk is JSON so leading spaces survive
          this.setExplanation(key, { text, loading: true, error: '' });
        } else if (name === 'error') {
          throw new Error("L'IA est indisponible pour le moment, réessayez dans un instant."); // the AI failed (the server detail is in its log)
        }
      });
      this.setExplanation(key, { text, loading: false, error: '' });
    } catch (e) {
      if (this.abort.signal.aborted) return; // the student left the page
      const previous = this.explanations()[key];
      this.setExplanation(key, { text: previous?.text ?? '', loading: false, error: (e as Error).message || 'Explication impossible.' });
    }
  }

  private setExplanation(key: string, value: { text: string; loading: boolean; error: string }) {
    this.explanations.update((all) => ({ ...all, [key]: value }));
  }
}
