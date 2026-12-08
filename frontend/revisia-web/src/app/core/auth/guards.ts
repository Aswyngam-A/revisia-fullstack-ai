import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, Role } from './auth.service';

/** Blocks a route when nobody is logged in. */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() ? true : inject(Router).createUrlTree(['/login']);
};

/** Blocks a route for the other role: a student typing /teacher in the address bar goes back to /student. */
export const roleGuard =
  (role: Role): CanActivateFn =>
  () => {
    const auth = inject(AuthService);
    const user = auth.user();
    if (!user) return inject(Router).createUrlTree(['/login']);
    return user.role === role ? true : inject(Router).createUrlTree([auth.homeFor(user.role)]);
  };

/** For "/" and unknown addresses: logged in goes to the home of their role, otherwise to the login page. */
export const homeGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const user = auth.user();
  return inject(Router).createUrlTree([user ? auth.homeFor(user.role) : '/login']);
};
