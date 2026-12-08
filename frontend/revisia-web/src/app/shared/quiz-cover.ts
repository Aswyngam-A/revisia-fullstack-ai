import { HttpClient } from '@angular/common/http';
import { Component, OnDestroy, effect, inject, input, signal } from '@angular/core';
import { API_URL } from '../core/api/api-url';

/**
 * Cover image of a course. An <img src> cannot send the Authorization header, so we download the image
 * with HttpClient (the interceptor adds the token) and show it from a temporary blob: URL.
 */
@Component({
  selector: 'app-quiz-cover',
  template: `
    @if (url()) {
      <img [src]="url()" alt="Couverture du cours" />
    } @else {
      <div class="placeholder"></div>
    }
  `,
  styles: `
    img, .placeholder { width: 100%; height: 100%; object-fit: cover; display: block; }
    .placeholder { background: var(--mat-sys-surface-variant); }
    :host { display: block; }
  `,
})
export class QuizCover implements OnDestroy {
  courseId = input.required<string | number>();

  private http = inject(HttpClient);
  protected url = signal<string | null>(null);

  constructor() {
    effect(() => {
      const id = this.courseId();
      this.http.get(`${API_URL}/api/courses/${id}/cover`, { responseType: 'blob' }).subscribe({
        next: (blob) => {
          this.release();
          this.url.set(URL.createObjectURL(blob));
        },
        error: () => this.url.set(null), // no cover: grey box
      });
    });
  }

  ngOnDestroy() {
    this.release();
  }

  private release() {
    const old = this.url();
    if (old) URL.revokeObjectURL(old); // free the memory held by the blob
  }
}
