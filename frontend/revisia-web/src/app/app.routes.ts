import { Routes } from '@angular/router';
import { authGuard, homeGuard, roleGuard } from './core/auth/guards';
import { Login } from './features/auth/login';
import { NewQuiz } from './features/teacher/new-quiz';
import { Dashboard } from './features/teacher/dashboard';
import { MyQuizzes } from './features/teacher/my-quizzes';
import { ReviewQuiz } from './features/teacher/review-quiz';
import { QuizList } from './features/student/quiz-list';
import { Result } from './features/student/result';
import { TakeQuiz } from './features/student/take-quiz';

export const routes: Routes = [
  { path: 'login', component: Login },
  // roleGuard: a teacher cannot open /student and a student cannot open /teacher
  { path: 'teacher', component: MyQuizzes, canActivate: [authGuard, roleGuard('TEACHER')] },
  { path: 'teacher/new', component: NewQuiz, canActivate: [authGuard, roleGuard('TEACHER')] },
  { path: 'teacher/quizzes/:id', component: ReviewQuiz, canActivate: [authGuard, roleGuard('TEACHER')] },
  { path: 'teacher/quizzes/:id/dashboard', component: Dashboard, canActivate: [authGuard, roleGuard('TEACHER')] },
  { path: 'student', component: QuizList, canActivate: [authGuard, roleGuard('STUDENT')] },
  { path: 'student/result', component: Result, canActivate: [authGuard, roleGuard('STUDENT')] },
  { path: 'student/quizzes/:id', component: TakeQuiz, canActivate: [authGuard, roleGuard('STUDENT')] },
  // "/" and any unknown address: homeGuard redirects (to the user's home, or to /login)
  { path: '**', canActivate: [homeGuard], children: [] },
];
