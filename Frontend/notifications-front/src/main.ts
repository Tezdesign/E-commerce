import { bootstrapApplication } from '@angular/platform-browser';
import Keycloak from 'keycloak-js';
import { App } from './app/app';
import { appConfig } from './app/app.config';
import { CONFIG } from './app/config';
import { KEYCLOAK } from './app/core/auth.service';

/**
 * 1) Connexion Keycloak (redirection vers la page de login, flux Authorization Code + PKCE).
 * 2) Démarrage d'Angular une fois l'utilisateur authentifié.
 */
const keycloak = new Keycloak(CONFIG.keycloak);

keycloak
  .init({ onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false })
  .then(() =>
    bootstrapApplication(App, {
      ...appConfig,
      providers: [...appConfig.providers, { provide: KEYCLOAK, useValue: keycloak }],
    }),
  )
  .catch((err) => {
    console.error(err);
    document.body.innerHTML =
      '<main style="font-family:sans-serif;padding:2rem"><h1>Keycloak injoignable</h1>' +
      '<p>Démarrez Keycloak sur ' + CONFIG.keycloak.url + ' (start-keycloak.bat), puis rechargez la page.</p></main>';
  });
