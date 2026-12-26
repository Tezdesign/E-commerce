import { provideZoneChangeDetection } from "@angular/core";
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors, HttpInterceptorFn } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { from, switchMap } from 'rxjs';
import { keycloak } from './app/auth';
import { AppComponent } from './app/app.component';
import { PageComponent } from './app/page.component';
import { DashboardComponent } from './app/dashboard.component';

const auth: HttpInterceptorFn = (req, next) =>
  from(keycloak.updateToken(30)).pipe(switchMap(() =>
    next(req.clone({ setHeaders: { Authorization: `Bearer ${keycloak.token}` } }))));

keycloak.init({ onLoad: 'login-required', pkceMethod: 'S256' }).then(() =>
  bootstrapApplication(AppComponent, { providers: [
    provideZoneChangeDetection(),provideHttpClient(withInterceptors([auth])),
    provideRouter([
      { path: '', component: DashboardComponent },
      ...['livraisons', 'tournees', 'livreurs'].map(key => ({ path: key, component: PageComponent, data: { key } })),
      { path: '**', redirectTo: '' },
    ]),
  ] }));
