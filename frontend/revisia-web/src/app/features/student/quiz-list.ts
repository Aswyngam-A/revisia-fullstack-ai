import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { GraphqlService } from '../../core/api/graphql.service';
import { QuizCover } from '../../shared/quiz-cover';
import { DIFFICULTY_LABELS } from '../../shared/quiz-status';

interface PublishedQuiz {
  id: string;
  courseId: string;
  title: string;
  difficulty: string;
  questionCount: number;
}

const PUBLISHED = `{ publishedQuizzes { id courseId title difficulty questionCount } }`;

/** Student step 1: the quizzes the teachers have published. */
@Component({
  selector: 'app-quiz-list',
  imports: [RouterLink, MatButtonModule, MatCardModule, MatProgressSpinnerModule, QuizCover],
  template: `
    <div class="page">
      <div class="page-header"><h1>Quiz disponibles</h1></div>

      @if (error()) {
        <div class="state-box error"><span class="material-symbols-outlined">error</span><p>{{ error() }}</p></div>
      } @else if (!loaded()) {
        <div class="state-box"><mat-spinner diameter="36" /><p>Chargement des quiz…</p></div>
      } @else if (quizzes().length === 0) {
        <div class="state-box">
          <span class="material-symbols-outlined">quiz</span>
          <p>Aucun quiz publié pour le moment. Revenez bientôt !</p>
        </div>
      }

      <div class="grid">
        @for (quiz of quizzes(); track quiz.id) {
          <mat-card appearance="outlined">
            <div class="cover"><app-quiz-cover [courseId]="quiz.courseId" /></div>
            <mat-card-content class="body">
              <span class="chip">{{ difficulty(quiz.difficulty) }}</span>
              <h2>{{ quiz.title }}</h2>
              <p class="meta">{{ quiz.questionCount }} questions</p>
            </mat-card-content>
            <mat-card-actions>
              <a mat-flat-button [routerLink]="['/student/quizzes', quiz.id]">Passer le quiz</a>
            </mat-card-actions>
          </mat-card>
        }
      </div>
    </div>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 16px; }
    mat-card { display: flex; flex-direction: column; overflow: hidden; }
    .cover { height: 150px; overflow: hidden; background: var(--mat-sys-surface-container); }
    .body { flex: 1; padding-top: 16px; }
    h2 { margin: 8px 0 4px; font: var(--mat-sys-title-medium); }
    .meta { margin: 0; font: var(--mat-sys-body-small); color: var(--mat-sys-on-surface-variant); }
    mat-card-actions { padding: 8px 16px 16px; }
  `,
})
export class QuizList {
  private graphql = inject(GraphqlService);

  quizzes = signal<PublishedQuiz[]>([]);
  loaded = signal(false);
  error = signal('');

  constructor() {
    this.graphql.request<{ publishedQuizzes: PublishedQuiz[] }>('/api/quizzes/graphql', PUBLISHED).subscribe({
      next: (data) => {
        this.quizzes.set(data.publishedQuizzes);
        this.loaded.set(true);
      },
      error: (err) => this.error.set(err.message || 'Impossible de charger les quiz.'),
    });
  }

  difficulty(code: string) {
    return DIFFICULTY_LABELS[code] ?? code;
  }
}
