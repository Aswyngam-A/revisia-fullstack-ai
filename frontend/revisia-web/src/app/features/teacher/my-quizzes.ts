import { DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { GraphqlService } from '../../core/api/graphql.service';
import { NotificationService } from '../../core/notifications/notification.service';
import { QuizCover } from '../../shared/quiz-cover';
import { QuizStatus, STATUS_LABELS } from '../../shared/quiz-status';

interface QuizItem {
  id: string;
  courseId: string;
  title: string;
  status: QuizStatus;
  createdAt: string;
}

const MY_QUIZZES = `{ myQuizzes { id courseId title status createdAt } }`;

/** Teacher home: all my quizzes with their cover, title and status. */
@Component({
  selector: 'app-my-quizzes',
  imports: [RouterLink, MatButtonModule, MatCardModule, MatProgressSpinnerModule, QuizCover, DatePipe],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Mes quiz</h1>
        <a mat-flat-button routerLink="/teacher/new">
          <span class="material-symbols-outlined">add</span> Nouveau quiz
        </a>
      </div>

      @if (error()) {
        <div class="state-box error">
          <span class="material-symbols-outlined">error</span>
          <p>{{ error() }}</p>
        </div>
      } @else if (!loaded()) {
        <div class="state-box"><mat-spinner diameter="36" /><p>Chargement des quiz…</p></div>
      } @else if (quizzes().length === 0) {
        <div class="state-box">
          <span class="material-symbols-outlined">quiz</span>
          <p>Aucun quiz pour le moment. Importez un cours PDF pour en générer un.</p>
          <a mat-flat-button routerLink="/teacher/new">Créer mon premier quiz</a>
        </div>
      }

      <div class="grid">
        @for (quiz of quizzes(); track quiz.id) {
          <mat-card appearance="outlined">
            <div class="cover"><app-quiz-cover [courseId]="quiz.courseId" /></div>
            <mat-card-content class="body">
              <span [class]="'chip ' + quiz.status.toLowerCase()">{{ label(quiz.status) }}</span>
              <h2>{{ quiz.title }}</h2>
              <p class="date">{{ quiz.createdAt | date: 'dd/MM/yyyy HH:mm' }}</p>
            </mat-card-content>
            <mat-card-actions>
              @if (quiz.status === 'DRAFT') {
                <a mat-flat-button [routerLink]="['/teacher/quizzes', quiz.id]">Relire et publier</a>
              } @else if (quiz.status === 'PUBLISHED') {
                <a mat-button [routerLink]="['/teacher/quizzes', quiz.id]">Voir</a>
                <a mat-flat-button [routerLink]="['/teacher/quizzes', quiz.id, 'dashboard']">Résultats</a>
              } @else if (quiz.status === 'FAILED') {
                <a mat-button [routerLink]="['/teacher/quizzes', quiz.id]">Voir l'erreur</a>
              } @else {
                <span class="wait"><mat-spinner diameter="18" /> L'IA rédige le brouillon…</span>
              }
            </mat-card-actions>
          </mat-card>
        }
      </div>
    </div>
  `,
  styles: `
    .page-header a .material-symbols-outlined { font-size: 20px; margin-right: 4px; vertical-align: middle; }
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 16px; }
    mat-card { display: flex; flex-direction: column; overflow: hidden; }
    .cover { height: 150px; overflow: hidden; background: var(--mat-sys-surface-container); }
    .body { flex: 1; padding-top: 16px; }
    h2 { margin: 8px 0 4px; font: var(--mat-sys-title-medium); }
    .date { margin: 0; font: var(--mat-sys-body-small); color: var(--mat-sys-on-surface-variant); }
    mat-card-actions { padding: 8px 16px 16px; gap: 8px; }
    .wait { display: inline-flex; align-items: center; gap: 8px; color: var(--mat-sys-on-surface-variant); }
  `,
})
export class MyQuizzes {
  private graphql = inject(GraphqlService);
  private notifications = inject(NotificationService);

  quizzes = signal<QuizItem[]>([]);
  loaded = signal(false);
  error = signal('');

  constructor() {
    // runs once at the start, and again each time a "draft ready / failed" notification arrives,
    // so a GENERATING card turns into a DRAFT by itself
    effect(() => {
      this.notifications.lastEvent();
      this.load();
    });
  }

  label(status: QuizStatus) {
    return STATUS_LABELS[status];
  }

  private load() {
    this.graphql.request<{ myQuizzes: QuizItem[] }>('/api/quizzes/graphql', MY_QUIZZES).subscribe({
      next: (data) => {
        this.quizzes.set(data.myQuizzes); // already newest first (sorted by quiz-service)
        this.loaded.set(true);
        this.error.set('');
      },
      error: (err) => this.error.set(err.message || 'Impossible de charger les quiz.'),
    });
  }
}
