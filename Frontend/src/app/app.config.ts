import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';

import {
  INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG,
  includeBearerTokenInterceptor,
  provideKeycloak,
} from 'keycloak-angular';

import { routes } from './app.routes';
import { authInterceptor } from './notifications/core/auth.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    provideKeycloak({
      config: { url: 'http://localhost:8089', realm: 'tunicraft', clientId: 'angular' },
      initOptions: { onLoad: 'check-sso', pkceMethod: 'S256' }
    }),
    // le jeton n'est ajoute qu'aux appels vers la gateway
    { provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, useValue: [{ urlPattern: /^\/(catalogue|paniers|commandes|paiements|factures|simulation|commun|api\/(livraisons|livreurs|tournees|avis|produits|artisans))(\/|\?|$)/ }] },
    provideHttpClient(withInterceptors([includeBearerTokenInterceptor, authInterceptor]))
  ]
};
