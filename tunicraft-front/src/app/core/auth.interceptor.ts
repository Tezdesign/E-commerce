import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth';

/** Seuls les appels vers notre backend recoivent le jeton (jamais Keycloak lui-meme ni l'API Claude) */
const API_TUNICRAFT = ['/paiements', '/factures', '/simulation', '/gateway-health', '/paiement-health'];

/**
 * Ajoute "Authorization: Bearer <jeton>" aux appels du backend TuniCraft.
 * Le jeton est renouvele avant expiration ; un 401 du backend renvoie a la page de connexion.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!API_TUNICRAFT.some((p) => req.url.startsWith(p))) {
    return next(req);
  }
  const auth = inject(AuthService);
  return from(auth.jeton()).pipe(
    switchMap((jeton) =>
      next(jeton ? req.clone({ setHeaders: { Authorization: `Bearer ${jeton}` } }) : req),
    ),
    catchError((e) => {
      if (e instanceof HttpErrorResponse && e.status === 401) {
        auth.deconnecter();
      }
      return throwError(() => e);
    }),
  );
};
