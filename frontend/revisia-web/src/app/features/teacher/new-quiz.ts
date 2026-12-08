import { HttpClient } from '@angular/common/http';
import { CUSTOM_ELEMENTS_SCHEMA, Component, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { MatSnackBar } from '@angular/material/snack-bar';
import { API_URL } from '../../core/api/api-url';
import { GraphqlService } from '../../core/api/graphql.service';

const REQUEST_QUIZ = `
  mutation($courseId: ID!, $difficulty: Difficulty!, $questionCount: Int!) {
    requestQuiz(courseId: $courseId, difficulty: $difficulty, questionCount: $questionCount) { id status }
  }`;

/** Teacher steps 1 and 2: upload the PDF course, then ask for a quiz. */
@Component({
  selector: 'app-new-quiz',
  schemas: [CUSTOM_ELEMENTS_SCHEMA], // lets Angular accept the unknown tag <rv-pdf-dropzone>
  imports: [FormsModule, RouterLink, MatProgressSpinnerModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <div class="page narrow">
      <a class="back-link" routerLink="/teacher"><span class="material-symbols-outlined">arrow_back</span> Mes quiz</a>
      <div class="page-header">
        <h1>Nouveau quiz</h1>
      </div>
      <p class="intro">Importez votre cours en PDF : l'IA prépare un brouillon, vous le relisez puis vous le publiez.</p>
      <mat-card appearance="outlined">
        <mat-card-content>
          <form #f="ngForm" (ngSubmit)="submit(f)">
            <mat-form-field appearance="outline">
              <mat-label>Titre du cours</mat-label>
              <input matInput name="title" [(ngModel)]="title" required />
              <mat-hint>Ce titre sert aussi de nom de cours.</mat-hint>
            </mat-form-field>

            <!-- our web component (see shared/web-components): its event "fileSelected" carries the File in detail.
                 The @if recreates it after a submit, which empties its file name. -->
            <div class="file">
              @if (showDropzone()) {
                <rv-pdf-dropzone (fileSelected)="onFile($event)"></rv-pdf-dropzone>
              }
            </div>

            <mat-form-field appearance="outline">
              <mat-label>Difficulté</mat-label>
              <mat-select name="difficulty" [(ngModel)]="difficulty">
                <mat-option value="EASY">Facile</mat-option>
                <mat-option value="MEDIUM">Moyen</mat-option>
                <mat-option value="HARD">Difficile</mat-option>
              </mat-select>
            </mat-form-field>

            <mat-form-field appearance="outline">
              <mat-label>Nombre de questions (5 à 20)</mat-label>
              <input matInput type="number" name="count" [(ngModel)]="questionCount" min="5" max="20" required />
              @if (!countValid()) { <mat-error>Entrez un nombre entier entre 5 et 20.</mat-error> }
            </mat-form-field>

            @if (error()) {
              <p class="error">{{ error() }}</p>
            }
            <button mat-flat-button type="submit" [disabled]="!canSubmit()">
              @if (sending()) { <mat-spinner diameter="20" /> } @else { Générer le quiz }
            </button>
          </form>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .narrow { max-width: 560px; }
    .intro { margin: 0 0 16px; color: var(--mat-sys-on-surface-variant); }
    mat-card { padding: 8px; }
    form { display: flex; flex-direction: column; gap: 4px; padding-top: 16px; }
    form button { height: 48px; }
    .file { display: flex; flex-direction: column; gap: 6px; margin-bottom: 20px; }
    .error { color: var(--mat-sys-error); margin: 0 0 8px; }
  `,
})
export class NewQuiz {
  private http = inject(HttpClient);
  private graphql = inject(GraphqlService);
  private snackBar = inject(MatSnackBar);

  title = '';
  file: File | null = null;
  difficulty = 'MEDIUM';
  questionCount = 10;
  sending = signal(false);
  showDropzone = signal(true);
  error = signal('');

  onFile(event: Event) {
    this.file = (event as CustomEvent<File>).detail ?? null;
  }

  countValid() {
    const n = this.questionCount;
    return Number.isInteger(n) && n >= 5 && n <= 20;
  }

  canSubmit() {
    const n = this.questionCount;
    return !this.sending() && !!this.title.trim() && !!this.file && Number.isInteger(n) && n >= 5 && n <= 20;
  }

  submit(form: NgForm) {
    if (!this.canSubmit()) return;
    this.sending.set(true);
    this.error.set('');

    // step 1: the PDF goes to course-service (multipart/form-data, REST)
    const body = new FormData();
    body.append('title', this.title.trim());
    body.append('file', this.file!);
    this.http.post<{ id: number }>(`${API_URL}/api/courses`, body).subscribe({
      next: (course) => this.requestQuiz(course.id, form),
      error: (err) => this.fail(err.status === 422 ? 'Ce PDF ne contient pas de texte exploitable.'
        : err.status === 413 ? 'Fichier trop volumineux (20 Mo maximum).'
        : 'Envoi du PDF impossible, réessayez.'),
    });
  }

  // step 2: ask for the quiz (GraphQL). It returns at once with status GENERATING;
  // the AI works in the background and the notification arrives later (NotificationService).
  private requestQuiz(courseId: number, form: NgForm) {
    this.graphql
      .request('/api/quizzes/graphql', REQUEST_QUIZ, {
        courseId, difficulty: this.difficulty, questionCount: this.questionCount,
      })
      .subscribe({
        next: () => {
          this.snackBar.open('Génération lancée. Vous serez prévenu quand le brouillon sera prêt.', 'OK', { duration: 6000 });
          // empty the form (resetForm also clears the red "required" state)
          form.resetForm({ difficulty: 'MEDIUM', count: 10 });
          this.file = null;
          this.showDropzone.set(false); // destroy and recreate the dropzone to empty it
          setTimeout(() => this.showDropzone.set(true));
          this.sending.set(false);
        },
        error: (err) => this.fail(err.message || 'Demande de quiz impossible.'),
      });
  }

  private fail(message: string) {
    this.error.set(message);
    this.sending.set(false);
  }
}
