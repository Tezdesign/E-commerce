import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { AuthService } from './core/auth.service';

/** Les écrans d'administration ne s'affichent qu'au rôle admin (le backend le vérifie aussi). */
const adminSeulement: CanActivateFn = () =>
  inject(AuthService).isAdmin || inject(Router).createUrlTree(['/notifications']);

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'notifications' },
  { path: 'notifications', title: 'Mes notifications', loadComponent: () => import('./pages/mes-notifications').then((m) => m.MesNotifications) },
  { path: 'admin/suivi', title: 'Suivi des notifications', canActivate: [adminSeulement], loadComponent: () => import('./pages/admin-suivi').then((m) => m.AdminSuivi) },
  { path: 'admin/modeles', title: 'Modèles de messages', canActivate: [adminSeulement], loadComponent: () => import('./pages/admin-modeles').then((m) => m.AdminModeles) },
  { path: 'admin/simulation', title: 'Simuler un événement', canActivate: [adminSeulement], loadComponent: () => import('./pages/admin-simulation').then((m) => m.AdminSimulation) },
  { path: '**', redirectTo: 'notifications' },
];
