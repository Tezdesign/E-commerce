import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { CONFIG } from './config';
import { AuthService, Role } from './core/auth.service';

/** L'écran ne s'affiche qu'au bon rôle (le backend le vérifie aussi). */
const reserve = (role: Role): CanActivateFn => () =>
  inject(AuthService).a(role) || inject(Router).createUrlTree(['/produits']);

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'produits' },
  { path: 'produits', title: 'Produits et avis', loadComponent: () => import('./pages/produits').then((m) => m.Produits) },
  { path: 'produits/:produitId', title: 'Avis sur un produit', loadComponent: () => import('./pages/fiche-produit').then((m) => m.FicheProduit) },
  { path: 'mes-avis', title: 'Mes avis', canActivate: [reserve('CLIENT')], loadComponent: () => import('./pages/mes-avis').then((m) => m.MesAvis) },
  { path: 'artisan', title: 'Ma réputation', canActivate: [reserve('ARTISAN')], loadComponent: () => import('./pages/artisan').then((m) => m.Artisan) },
  { path: 'admin/moderation', title: 'Modération', canActivate: [reserve('ADMIN')], loadComponent: () => import('./pages/admin-moderation').then((m) => m.AdminModeration) },
  { path: 'admin/simulation', title: 'Simulation', canActivate: [reserve('ADMIN')], loadComponent: () => import('./pages/admin-simulation').then((m) => m.AdminSimulation) },
  ...(CONFIG.demo ? [{ path: 'connexion', title: 'Connexion', loadComponent: () => import('./pages/connexion-demo').then((m) => m.ConnexionDemo) }] : []),
  { path: '**', redirectTo: 'produits' },
];
