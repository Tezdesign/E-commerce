import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';
import { CONFIG } from './app/config';
import { AuthService } from './app/core/auth.service';
import { DemoAuth } from './app/core/demo-auth.service';
import { KeycloakAuth } from './app/core/keycloak-auth.service';

/**
 * 1) Retrouver une éventuelle session (Keycloak, ou compte de démonstration).
 * 2) Démarrer Angular, connecté ou non : lire les avis est public.
 */
async function demarrer(): Promise<void> {
  const auth: AuthService = CONFIG.demo ? new DemoAuth() : new KeycloakAuth();
  await auth.initialiser();
  await bootstrapApplication(App, {
    ...appConfig,
    providers: [...appConfig.providers, { provide: AuthService, useValue: auth }],
  });
}

demarrer().catch((err) => console.error(err));
