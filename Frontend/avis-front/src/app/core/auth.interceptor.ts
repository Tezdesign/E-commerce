import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { CONFIG } from '../config';
import { AuthService } from './auth.service';
import { DemoAuth } from './demo-auth.service';

/** Ajoute "Authorization: Bearer <jeton>" aux appels vers l'API (jamais vers un autre site). */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(CONFIG.apiUrl + '/')) {
    return next(req);
  }
  const auth = inject(AuthService);
  return from(auth.jeton()).pipe(
    switchMap((jeton) => {
      if (!jeton) return next(req);
      const avecJeton = next(req.clone({ setHeaders: { Authorization: `Bearer ${jeton}` } }));
      if (!(auth instanceof DemoAuth)) return avecJeton;
      return avecJeton.pipe(
        catchError((e: unknown) => {
          if (e instanceof HttpErrorResponse && e.status === 401) auth.oublier();
          return throwError(() => e);
        }),
      );
    }),
  );
};
