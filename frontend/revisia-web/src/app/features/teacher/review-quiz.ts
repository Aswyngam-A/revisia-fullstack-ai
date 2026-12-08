import { CUSTOM_ELEMENTS_SCHEMA, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatRadioModule } from '@angular/material/radio';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { GraphqlService } from '../../core/api/graphql.service';
import { confirmDialog } from '../../shared/confirm-dialog';
import { QuizStatus, STATUS_LABELS } from '../../shared/quiz-status';

const PATH = '/api/quizzes/graphql';

const QUIZ = `query($id: ID!) { quiz(id: $id) {
  id title status errorMessage
  questions { id text explanation choices { id text correct } }
} }`;
const UPDATE = `mutation($id: ID!, $input: QuestionInput!) { updateQuestion(id: $id, input: $input) { id } }`;
const DELETE = `mutation($id: ID!) { deleteQuestion(id: $id) }`;
const PUBLISH = `mutation($id: ID!) { publishQuiz(id: $id) { id status } }`;

interface ServerQuestion {
  id: string;
  text: string;
  explanation: string;
  choices: { id: string; text: string; correct: boolean }[];
}

/** What the teacher edits for one question. `saved` is a snapshot to know if there are unsaved changes. */
interface EditableQuestion {
  id: string;
  text: string;
  explanation: string;
  choices: string[]; // the 4 choice texts
  correct: number; // index (0-3) of the correct choice
  saved: string;
}

const snapshot = (q: Omit<EditableQuestion, 'saved'>) =>
  JSON.stringify([q.text, q.explanation, q.choices, q.correct]);

/** Teacher steps 3 and 4: review the AI draft, edit or delete questions, then publish. */
@Component({
  selector: 'app-review-quiz',
  schemas: [CUSTOM_ELEMENTS_SCHEMA], // for the <rv-question-card> web component
  imports: [FormsModule, RouterLink, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatRadioModule, MatProgressSpinnerModule],
  template: `
    <div class="page narrow">
      <a class="back-link" routerLink="/teacher"><span class="material-symbols-outlined">arrow_back</span> Mes quiz</a>

      @if (error()) {
        <div class="state-box error"><span class="material-symbols-outlined">error</span><p>{{ error() }}</p></div>
      } @else if (!title()) {
        <div class="state-box"><mat-spinner diameter="36" /><p>Chargement du quiz…</p></div>
      }

      @if (title()) {
        <div class="page-header">
          <div>
            <h1>{{ title() }}</h1>
            <span [class]="'chip ' + status().toLowerCase()">{{ statusLabel() }}</span>
            @if (editable()) { <span class="count">{{ questions().length }} questions</span> }
          </div>
          @if (editable()) {
            <button mat-flat-button (click)="publish()" [disabled]="busy() || hasUnsaved() || questions().length === 0">
              Publier
            </button>
          }
        </div>

        @if (status() === 'PUBLISHED') {
          <div class="notice"><span class="material-symbols-outlined">lock</span> Ce quiz est publié : il ne peut plus être modifié.</div>
        } @else if (status() === 'FAILED') {
          <div class="notice bad"><span class="material-symbols-outlined">error</span> La génération a échoué : {{ errorMessage() }}</div>
        } @else if (status() === 'GENERATING') {
          <div class="notice"><mat-spinner diameter="18" /> La génération est en cours…</div>
        } @else if (hasUnsaved()) {
          <div class="notice"><span class="material-symbols-outlined">edit</span> Enregistrez vos modifications avant de publier.</div>
        } @else if (questions().length === 0) {
          <div class="notice bad"><span class="material-symbols-outlined">warning</span> Il ne reste aucune question : un quiz publié en a besoin d'au moins une.</div>
        }

        @if (editable()) {
          @for (q of questions(); track q.id; let i = $index) {
            <mat-card appearance="outlined" [class.dirty]="isDirty(q)">
              <mat-card-header>
                <mat-card-title>Question {{ i + 1 }}</mat-card-title>
                @if (isDirty(q)) { <span class="chip draft">Modifiée</span> }
              </mat-card-header>
              <mat-card-content>
                <mat-form-field appearance="outline" class="full">
                  <mat-label>Énoncé</mat-label>
                  <textarea matInput [(ngModel)]="q.text" [name]="'text' + q.id" rows="2"></textarea>
                </mat-form-field>

                <p class="legend">Cochez la bonne réponse :</p>
                <!-- one radio per choice: the selected one is the correct answer -->
                <mat-radio-group [(ngModel)]="q.correct" [name]="'correct' + q.id">
                  @for (choice of q.choices; track $index; let c = $index) {
                    <div class="choice">
                      <mat-radio-button [value]="c" aria-label="Bonne réponse"></mat-radio-button>
                      <mat-form-field appearance="outline" class="full">
                        <mat-label>Choix {{ c + 1 }}{{ q.correct === c ? ' (bonne réponse)' : '' }}</mat-label>
                        <input matInput [ngModel]="q.choices[c]" (ngModelChange)="q.choices[c] = $event"
                               [name]="'choice' + q.id + '-' + c" />
                      </mat-form-field>
                    </div>
                  }
                </mat-radio-group>

                <mat-form-field appearance="outline" class="full">
                  <mat-label>Explication</mat-label>
                  <textarea matInput [(ngModel)]="q.explanation" [name]="'expl' + q.id" rows="2"></textarea>
                  @if (!isValid(q)) { <mat-error>Tous les champs doivent être remplis.</mat-error> }
                </mat-form-field>
              </mat-card-content>
              <mat-card-actions>
                <button mat-button class="del" (click)="remove(q)" [disabled]="busy()">
                  <span class="material-symbols-outlined">delete</span> Supprimer
                </button>
                <button mat-flat-button (click)="save(q)" [disabled]="busy() || !isDirty(q) || !isValid(q)">Enregistrer</button>
              </mat-card-actions>
            </mat-card>
          }
        } @else {
          <!-- read-only: the web component shows the question with its correct answer and explanation -->
          @for (q of raw(); track q.id; let i = $index) {
            <rv-question-card class="readonly" mode="review" [index]="i + 1" [question]="q"></rv-question-card>
          }
        }
      }
    </div>
  `,
  styles: `
    .narrow { max-width: 820px; }
    .count { margin-left: 8px; color: var(--mat-sys-on-surface-variant); font: var(--mat-sys-label-large); }
    .notice { display: flex; align-items: center; gap: 8px; padding: 12px 16px; margin-bottom: 16px; border-radius: 12px;
              background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .notice.bad { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    mat-card { margin-bottom: 16px; padding: 8px 8px 0; }
    mat-card.dirty { border-color: var(--mat-sys-tertiary); }
    mat-card-header { display: flex; align-items: center; justify-content: space-between; padding-bottom: 8px; }
    mat-card-actions { justify-content: space-between; padding: 8px 16px 16px; }
    .full { width: 100%; }
    .legend { margin: 0 0 4px; color: var(--mat-sys-on-surface-variant); font: var(--mat-sys-label-large); }
    .readonly { display: block; margin-bottom: 16px; }
    .choice { display: flex; align-items: flex-start; gap: 8px; }
    .choice mat-radio-button { margin-top: 8px; }
    .del { color: var(--mat-sys-error); }
    .del .material-symbols-outlined { font-size: 20px; margin-right: 4px; vertical-align: middle; }
  `,
})
export class ReviewQuiz implements OnInit {
  /** The :id of the route (bound to the input by withComponentInputBinding). */
  id = input.required<string>();

  private graphql = inject(GraphqlService);
  private snackBar = inject(MatSnackBar);
  private router = inject(Router);
  private dialog = inject(MatDialog);

  title = signal('');
  status = signal<QuizStatus>('DRAFT');
  errorMessage = signal('');
  questions = signal<EditableQuestion[]>([]);
  raw = signal<ServerQuestion[]>([]); // the questions as sent by the server (for the read-only view)
  busy = signal(false);
  error = signal('');

  // questions can be edited only while the quiz is a DRAFT (the server enforces it too)
  editable = computed(() => this.status() === 'DRAFT');
  statusLabel = computed(() => STATUS_LABELS[this.status()]);

  // the route :id is only available once the component is created: ngOnInit is the place to read it
  ngOnInit() {
    this.load();
  }

  // A method, not a computed(): ngModel edits change the question objects in place, which a signal
  // cannot see. A method called from the template is re-evaluated at each change detection.
  hasUnsaved() {
    return this.questions().some((q) => this.isDirty(q));
  }

  isDirty(q: EditableQuestion) {
    return snapshot(q) !== q.saved;
  }

  // the server wants non-empty texts: same rule here to avoid a useless round trip
  isValid(q: EditableQuestion) {
    return !!q.text.trim() && !!q.explanation.trim() && q.choices.every((c) => !!c.trim());
  }

  save(q: EditableQuestion) {
    this.run(
      this.graphql.request(PATH, UPDATE, {
        id: q.id,
        input: {
          text: q.text.trim(),
          explanation: q.explanation.trim(),
          choices: q.choices.map((text, i) => ({ text: text.trim(), correct: i === q.correct })),
        },
      }),
      () => {
        q.saved = snapshot(q);
        this.snackBar.open('Question enregistrée.', 'OK', { duration: 3000 });
      },
    );
  }

  remove(q: EditableQuestion) {
    confirmDialog(this.dialog, {
      title: 'Supprimer la question ?',
      message: 'Cette question sera définitivement supprimée du brouillon.',
      confirmLabel: 'Supprimer',
      danger: true,
    }).subscribe((ok) => {
      if (!ok) return;
      this.run(this.graphql.request(PATH, DELETE, { id: q.id }), () => {
        this.questions.update((list) => list.filter((x) => x.id !== q.id));
        this.snackBar.open('Question supprimée.', 'OK', { duration: 3000 });
      });
    });
  }

  publish() {
    confirmDialog(this.dialog, {
      title: 'Publier ce quiz ?',
      message: 'Les étudiants pourront le passer et vous ne pourrez plus le modifier.',
      confirmLabel: 'Publier',
    }).subscribe((ok) => {
      if (!ok) return;
      this.run(this.graphql.request(PATH, PUBLISH, { id: this.id() }), () => {
        this.snackBar.open('Quiz publié.', 'OK', { duration: 4000 });
        this.router.navigateByUrl('/teacher');
      });
    });
  }

  private load() {
    this.graphql
      .request<{ quiz: { title: string; status: QuizStatus; errorMessage: string | null; questions: ServerQuestion[] } | null }>(
        PATH, QUIZ, { id: this.id() })
      .subscribe({
        next: ({ quiz }) => {
          if (!quiz) {
            this.error.set('Quiz introuvable.');
            return;
          }
          this.title.set(quiz.title);
          this.status.set(quiz.status);
          this.errorMessage.set(quiz.errorMessage ?? '');
          this.raw.set(quiz.questions);
          this.questions.set(quiz.questions.map((q) => this.toEditable(q)));
        },
        error: (err) => this.error.set(err.message || 'Impossible de charger le quiz.'),
      });
  }

  private toEditable(q: ServerQuestion): EditableQuestion {
    const editable = {
      id: q.id,
      text: q.text,
      explanation: q.explanation ?? '',
      choices: q.choices.map((c) => c.text),
      correct: Math.max(0, q.choices.findIndex((c) => c.correct)),
    };
    return { ...editable, saved: snapshot(editable) };
  }

  /** Runs one mutation with the buttons disabled; the server message is shown if it refuses. */
  private run(call: ReturnType<GraphqlService['request']>, onSuccess: () => void) {
    this.busy.set(true);
    call.subscribe({
      next: () => {
        this.busy.set(false);
        onSuccess();
      },
      error: (err) => {
        this.busy.set(false);
        this.snackBar.open(err.message || 'Action impossible.', 'OK', { duration: 6000 });
      },
    });
  }
}
