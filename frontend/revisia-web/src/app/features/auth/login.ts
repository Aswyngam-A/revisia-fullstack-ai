import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatProgressSpinnerModule],
  template: `
    <div class="center">
      <mat-card>
        <div class="head">
          <span class="material-symbols-outlined logo">school</span>
          <h1>Connexion</h1>
          <p>Révisez avec des quiz générés par l'IA et relus par votre enseignant.</p>
        </div>
        <mat-card-content>
          <form (ngSubmit)="submit()">
            <mat-form-field appearance="outline">
              <mat-label>Email</mat-label>
              <input matInput type="email" name="email" [(ngModel)]="email" required autocomplete="username" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Mot de passe</mat-label>
              <input matInput type="password" name="password" [(ngModel)]="password" required autocomplete="current-password" />
            </mat-form-field>
            @if (error()) {
              <p class="error">{{ error() }}</p>
            }
            <button mat-flat-button type="submit" [disabled]="loading() || !email || !password">
              @if (loading()) { <mat-spinner diameter="20" /> } @else { Se connecter }
            </button>
          </form>
        </mat-card-content>
      </mat-card>
    </div>
  `,
  styles: `
    .center { display: flex; justify-content: center; padding: 48px 16px; }
    mat-card { width: 100%; max-width: 400px; padding: 16px 8px; }
    .head { text-align: center; padding: 8px 16px 0; }
    .head .logo { font-size: 48px; color: var(--mat-sys-primary); }
    .head h1 { margin: 4px 0; font: var(--mat-sys-headline-small); }
    .head p { margin: 0; color: var(--mat-sys-on-surface-variant); }
    form { display: flex; flex-direction: column; gap: 4px; padding-top: 24px; }
    form button { height: 48px; }
    .error { color: var(--mat-sys-error); margin: 0 0 8px; }
  `,
})
export class Login {
  private auth = inject(AuthService);
  private router = inject(Router);

  email = '';
  password = '';
  loading = signal(false);
  error = signal('');

  submit() {
    this.loading.set(true);
    this.error.set('');
    this.auth.login(this.email, this.password).subscribe({
      // after login, each role goes to its own home page
      next: () => this.router.navigateByUrl(this.auth.homeFor(this.auth.user()!.role)),
      error: (err) => {
        this.loading.set(false);
        this.error.set(err.status === 401 ? 'Email ou mot de passe incorrect.' : 'Service indisponible, réessayez.');
      },
    });
  }
}
