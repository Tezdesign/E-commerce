import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth';

/** Pages reservees aux utilisateurs connectes : sinon, page de connexion */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.connecte() ? true : inject(Router).parseUrl('/login');
};

/**
 * Cache les pages d'administration aux clients.
 * Ce n'est qu'un confort d'affichage : la vraie protection reste cote serveur
 * (@PreAuthorize("hasRole('ADMIN')") dans Paiement renvoie 403).
 */
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.estAdmin ? true : inject(Router).parseUrl('/');
};
