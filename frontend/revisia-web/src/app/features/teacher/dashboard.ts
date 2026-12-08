import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableModule } from '@angular/material/table';
import { forkJoin } from 'rxjs';
import { GraphqlService } from '../../core/api/graphql.service';

// two services, two GraphQL endpoints: the title is in quiz-service, the statistics in attempt-service
const TITLE = `query($id: ID!) { quiz(id: $id) { title } }`;
const DASHBOARD = `query($id: ID!) { dashboard(quizId: $id) {
  attemptCount averageScore maxScore
  mostMissedQuestions { questionId questionText missRate }
} }`;

interface MissedQuestion {
  questionId: string;
  questionText: string;
  missRate: number; // 0 to 1
}

interface DashboardData {
  attemptCount: number;
  averageScore: number;
  maxScore: number;
  mostMissedQuestions: MissedQuestion[];
}

/** Teacher step 5: results of a published quiz. */
@Component({
  selector: 'app-dashboard',
  imports: [DecimalPipe, RouterLink, MatButtonModule, MatCardModule, MatProgressSpinnerModule, MatTableModule],
  template: `
    <div class="page">
      <a class="back-link" routerLink="/teacher"><span class="material-symbols-outlined">arrow_back</span> Mes quiz</a>
      <div class="page-header"><h1>Résultats{{ title() ? ' : ' + title() : '' }}</h1></div>

      @if (error()) {
        <div class="state-box error"><span class="material-symbols-outlined">error</span><p>{{ error() }}</p></div>
      } @else if (!data()) {
        <div class="state-box"><mat-spinner diameter="36" /><p>Chargement des résultats…</p></div>
      }

      @if (data(); as d) {
        <div class="figures">
          <mat-card appearance="outlined">
            <mat-card-content>
              <span class="material-symbols-outlined icon">groups</span>
              <div class="value">{{ d.attemptCount }}</div>
              <div class="label">Tentatives</div>
            </mat-card-content>
          </mat-card>
          <mat-card appearance="outlined">
            <mat-card-content>
              <span class="material-symbols-outlined icon">grade</span>
              <div class="value">{{ d.averageScore | number: '1.0-2' }} <small>/ {{ d.maxScore }}</small></div>
              <div class="label">Note moyenne</div>
            </mat-card-content>
          </mat-card>
        </div>

        <h2>Questions les plus ratées</h2>
        @if (d.mostMissedQuestions.length === 0) {
          <div class="state-box">
            <span class="material-symbols-outlined">hourglass_empty</span>
            <p>Aucune tentative pour le moment.</p>
          </div>
        } @else {
          <mat-card appearance="outlined" class="table-card">
            <table mat-table [dataSource]="d.mostMissedQuestions">
              <ng-container matColumnDef="questionText">
                <th mat-header-cell *matHeaderCellDef>Question</th>
                <td mat-cell *matCellDef="let q">{{ q.questionText }}</td>
              </ng-container>
              <ng-container matColumnDef="missRate">
                <th mat-header-cell *matHeaderCellDef class="rate">Taux d'échec</th>
                <td mat-cell *matCellDef="let q" class="rate">
                  <div class="bar"><div class="fill" [style.width.%]="q.missRate * 100"></div></div>
                  {{ q.missRate * 100 | number: '1.0-0' }} %
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="columns"></tr>
              <tr mat-row *matRowDef="let row; columns: columns"></tr>
            </table>
          </mat-card>
        }
      }
    </div>
  `,
  styles: `
    h2 { font: var(--mat-sys-title-large); margin: 24px 0 12px; }
    .figures { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 16px; }
    .figures mat-card-content { text-align: center; padding: 16px; }
    .icon { color: var(--mat-sys-primary); font-size: 32px; }
    .value { font: var(--mat-sys-display-small); line-height: 1.2; }
    .value small { font: var(--mat-sys-title-medium); color: var(--mat-sys-on-surface-variant); }
    .label { color: var(--mat-sys-on-surface-variant); }
    .table-card { overflow: hidden; }
    table { width: 100%; background: transparent; }
    td { padding: 12px 16px; }
    .rate { width: 160px; white-space: nowrap; }
    .bar { height: 6px; border-radius: 3px; background: var(--mat-sys-surface-container-highest); margin-bottom: 4px; }
    .fill { height: 100%; border-radius: 3px; background: var(--mat-sys-error); }
  `,
})
export class Dashboard implements OnInit {
  id = input.required<string>(); // the :id of the route

  private graphql = inject(GraphqlService);

  title = signal('');
  data = signal<DashboardData | null>(null);
  error = signal('');
  columns = ['questionText', 'missRate'];

  ngOnInit() {
    forkJoin({
      quiz: this.graphql.request<{ quiz: { title: string } | null }>('/api/quizzes/graphql', TITLE, { id: this.id() }),
      stats: this.graphql.request<{ dashboard: DashboardData }>('/api/attempts/graphql', DASHBOARD, { id: this.id() }),
    }).subscribe({
      next: ({ quiz, stats }) => {
        this.title.set(quiz.quiz?.title ?? '');
        this.data.set(stats.dashboard);
      },
      // for example 403 when the quiz belongs to another teacher: the server's message is shown
      error: (err) => this.error.set(err.message || 'Impossible de charger les résultats.'),
    });
  }
}
