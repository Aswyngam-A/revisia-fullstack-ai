import { HttpClient } from '@angular/common/http';
import { CUSTOM_ELEMENTS_SCHEMA, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { API_URL } from '../../core/api/api-url';
import { GraphqlService } from '../../core/api/graphql.service';
import { AttemptResult } from '../../shared/attempt-result';
import { confirmDialog } from '../../shared/confirm-dialog';
import { CardQuestion } from '../../shared/web-components/rv-question-card';

// A student gets NO "correct" and NO "explanation": the server sends null (answer key stays on the server)
const QUIZ = `query($id: ID!) { quiz(id: $id) { id title questions { id text choices { id text } } } }`;

/** Student steps 2 and 3: answer all the questions on one page, then submit. */
@Component({
  selector: 'app-take-quiz',
  schemas: [CUSTOM_ELEMENTS_SCHEMA], // for the <rv-question-card> web component
  imports: [RouterLink, MatButtonModule, MatProgressBarModule, MatProgressSpinnerModule],
  template: `
    <div class="page narrow">
      <a class="back-link" routerLink="/student"><span class="material-symbols-outlined">arrow_back</span> Quiz disponibles</a>

      @if (error()) {
        <div class="state-box error"><span class="material-symbols-outlined">error</span><p>{{ error() }}</p></div>
      } @else if (!title()) {
        <div class="state-box"><mat-spinner diameter="36" /><p>Chargement du quiz…</p></div>
      }

      @if (title()) {
        <div class="page-header"><h1>{{ title() }}</h1></div>

        <!-- sticky bar: progress + one button per question (filled when answered, click = scroll to it) -->
        <div class="progress">
          <div class="line">
            <strong>{{ answeredCount() }} / {{ questions().length }} réponses</strong>
          </div>
          <mat-progress-bar mode="determinate" [value]="percent()" />
          <div class="nav">
            @for (q of questions(); track q.id; let i = $index) {
              <button type="button" [class.done]="isAnswered(q.id)" (click)="goTo(q.id)"
                      [attr.aria-label]="'Aller à la question ' + (i + 1)">{{ i + 1 }}</button>
            }
          </div>
        </div>

        @for (q of questions(); track q.id; let i = $index) {
          <rv-question-card [id]="'q' + q.id" mode="answer" [index]="i + 1" [question]="q"
                            (choiceSelected)="onChoice($event)"></rv-question-card>
        }

        <div class="submit">
          <span class="left">{{ answeredCount() === questions().length ? 'Tout est répondu.' : questions().length - answeredCount() + ' question(s) sans réponse' }}</span>
          <button mat-flat-button (click)="submit()" [disabled]="sending()">
            @if (sending()) { <mat-spinner diameter="20" /> } @else { Envoyer mes réponses }
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .narrow { max-width: 780px; }
    .progress { position: sticky; top: 64px; z-index: 5; margin: 0 -8px 16px; padding: 12px 8px 8px;
                background: var(--mat-sys-surface-container-low); }
    .line { display: flex; justify-content: space-between; margin-bottom: 6px; }
    .nav { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
    .nav button { width: 32px; height: 32px; border-radius: 50%; cursor: pointer; font: var(--mat-sys-label-large);
                  border: 1px solid var(--mat-sys-outline); background: var(--mat-sys-surface); color: var(--mat-sys-on-surface); }
    .nav button.done { background: var(--mat-sys-primary); border-color: var(--mat-sys-primary); color: var(--mat-sys-on-primary); }
    rv-question-card { margin-bottom: 16px; scroll-margin-top: 150px; }
    .submit { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 8px 0 32px; }
    .left { color: var(--mat-sys-on-surface-variant); }
    .submit button { min-width: 200px; height: 48px; }
  `,
})
export class TakeQuiz implements OnInit {
  id = input.required<string>(); // the :id of the route

  private graphql = inject(GraphqlService);
  private http = inject(HttpClient);
  private router = inject(Router);
  private snackBar = inject(MatSnackBar);
  private dialog = inject(MatDialog);

  title = signal('');
  questions = signal<CardQuestion[]>([]);
  // questionId -> choiceId, filled by the "choiceSelected" events of the cards
  answers = signal<Record<string, string>>({});
  answeredCount = computed(() => Object.keys(this.answers()).length);
  percent = computed(() => (this.questions().length ? (100 * this.answeredCount()) / this.questions().length : 0));
  sending = signal(false);
  error = signal('');

  ngOnInit() {
    this.graphql
      .request<{ quiz: { title: string; questions: CardQuestion[] } | null }>('/api/quizzes/graphql', QUIZ, { id: this.id() })
      .subscribe({
        next: ({ quiz }) => {
          if (!quiz) {
            this.error.set('Quiz introuvable.');
            return;
          }
          this.title.set(quiz.title);
          this.questions.set(quiz.questions);
        },
        error: (err) => this.error.set(err.message || 'Impossible de charger le quiz.'),
      });
  }

  /** The web component fires a DOM CustomEvent: the data is in event.detail. */
  onChoice(event: Event) {
    const { questionId, choiceId } = (event as CustomEvent<{ questionId: string; choiceId: string }>).detail;
    this.answers.update((a) => ({ ...a, [questionId]: choiceId }));
  }

  isAnswered(questionId: string | number) {
    return String(questionId) in this.answers();
  }

  goTo(questionId: string | number) {
    document.getElementById('q' + questionId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  submit() {
    const missing = this.questions().length - this.answeredCount();
    if (missing === 0) {
      this.send();
      return;
    }
    // unanswered questions count as wrong (rule of the server): warn before sending
    confirmDialog(this.dialog, {
      title: 'Envoyer avec des questions sans réponse ?',
      message: `${missing} question(s) sans réponse compteront comme fausses.`,
      confirmLabel: 'Envoyer quand même',
    }).subscribe((ok) => ok && this.send());
  }

  private send() {
    this.sending.set(true);
    // only the choices are sent: the server computes the score (never trust the browser for it)
    const body = {
      quizId: Number(this.id()),
      answers: Object.entries(this.answers()).map(([questionId, choiceId]) => ({
        questionId: Number(questionId),
        choiceId: Number(choiceId),
      })),
    };
    this.http.post<AttemptResult>(`${API_URL}/api/attempts`, body).subscribe({
      // the result screen reads the result from the navigation state (it survives a refresh)
      next: (result) => this.router.navigate(['/student/result'], { state: { result } }),
      error: (err) => {
        this.sending.set(false);
        this.snackBar.open(
          err.status === 404 ? 'Ce quiz n\'est plus disponible.' : 'Envoi impossible, réessayez.', 'OK', { duration: 6000 });
      },
    });
  }
}
