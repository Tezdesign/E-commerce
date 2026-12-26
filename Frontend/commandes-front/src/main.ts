import { bootstrapApplication } from '@angular/platform-browser';
import { HttpInterceptorFn, provideHttpClient, withInterceptors } from '@angular/common/http';
import { from, switchMap } from 'rxjs';
import { App, keycloak } from './app';

const jeton: HttpInterceptorFn = (req, next) =>
  from(keycloak.updateToken(30)).pipe(switchMap(() =>
    next(req.clone({ setHeaders: { Authorization: `Bearer ${keycloak.token}` } }))));

keycloak.init({ onLoad: 'login-required' })
  .then(() => bootstrapApplication(App, { providers: [provideHttpClient(withInterceptors([jeton]))] }))
  .catch(() => document.body.textContent = 'Connexion à Keycloak impossible.');
