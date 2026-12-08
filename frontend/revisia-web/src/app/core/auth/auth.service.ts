import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { API_URL } from '../api/api-url';

export type Role = 'TEACHER' | 'STUDENT';

export interface User {
  id: number;
  name: string;
  role: Role;
}

const TOKEN_KEY = 'rv_token';

/** Who is logged in. The JWT is kept in localStorage so a page refresh does not log the user out. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);

  private tokenSignal = signal<string | null>(this.loadToken());

  readonly token = this.tokenSignal.asReadonly();
  /** The user is read from the token claims (sub = id, role, name): no extra request needed. */
  readonly user = computed<User | null>(() => this.decode(this.tokenSignal()));
  readonly isLoggedIn = computed(() => this.user() !== null);

  login(email: string, password: string) {
    return this.http
      .post<{ token: string }>(`${API_URL}/api/auth/login`, { email, password })
      .pipe(tap((res) => this.setToken(res.token)));
  }

  logout() {
    localStorage.removeItem(TOKEN_KEY);
    this.tokenSignal.set(null);
    this.router.navigateByUrl('/login');
  }

  /** Where each role starts. */
  homeFor(role: Role): string {
    return role === 'TEACHER' ? '/teacher' : '/student';
  }

  private setToken(token: string) {
    localStorage.setItem(TOKEN_KEY, token);
    this.tokenSignal.set(token);
  }

  private loadToken(): string | null {
    const token = localStorage.getItem(TOKEN_KEY);
    return this.decode(token) ? token : null; // an expired or broken token is ignored
  }

  // A JWT is 3 base64url parts; the middle one holds the claims. The signature is checked by the
  // gateway, not here: the browser only reads the claims to show the right screens.
  private decode(token: string | null): User | null {
    if (!token) return null;
    try {
      const b64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      const claims = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(b64), (c) => c.charCodeAt(0))));
      if (claims.exp * 1000 < Date.now()) return null;
      return { id: Number(claims.sub), name: claims.name, role: claims.role };
    } catch {
      return null;
    }
  }
}
