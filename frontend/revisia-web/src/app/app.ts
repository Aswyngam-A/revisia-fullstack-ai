import { Component, effect, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { AuthService } from './core/auth/auth.service';
import { NotificationService } from './core/notifications/notification.service';

@Component({
  imports: [RouterOutlet, MatToolbarModule, MatButtonModule],
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected auth = inject(AuthService);
  private notifications = inject(NotificationService);

  constructor() {
    // a logged-in teacher listens for "draft ready"; logout (or a student) closes the stream
    effect(() => {
      if (this.auth.user()?.role === 'TEACHER') this.notifications.start();
      else this.notifications.stop();
    });
  }
}
