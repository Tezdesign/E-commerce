import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import Keycloak from 'keycloak-js';

import { Boutique } from './boutique';
import { Categories } from './categories';
import { DetailProduit } from './detail-produit';
import { MesCommandes } from './mes-commandes';
import { MesProduits } from './mes-produits';

// confort seulement : les droits sont verifies par le microservice
const role = (nom: string): CanActivateFn => () =>
  inject(Keycloak).hasRealmRole(nom) || inject(Router).parseUrl('/boutique');

// un visiteur qui ouvre /notifications est envoyé à la page de connexion
const connecte: CanActivateFn = (_, state) => {
  const keycloak = inject(Keycloak);
  if (keycloak.authenticated) return true;
  keycloak.login({ redirectUri: location.origin + state.url });
  return false;
};

export const routes: Routes = [
  { path: 'boutique', component: Boutique, title: 'Boutique · TuniCraft' },
  { path: 'boutique/:id', component: DetailProduit, title: 'Produit · TuniCraft' },
  { path: 'mes-produits', component: MesProduits, canActivate: [role('ARTISAN')], title: 'Mes produits · TuniCraft' },
  { path: 'categories', component: Categories, canActivate: [role('ADMIN')], title: 'Catégories · TuniCraft' },
  // pas « /commandes » : ce chemin est celui de l'API (proxy.conf.json)
  { path: 'mes-commandes', component: MesCommandes, canActivate: [connecte], title: 'Mes commandes · TuniCraft' },
  { path: 'notifications', canActivate: [connecte], title: 'Mes notifications · TuniCraft',
    loadComponent: () => import('./notifications/pages/mes-notifications').then((m) => m.MesNotifications) },
  { path: 'admin/suivi', canActivate: [role('ADMIN')], title: 'Suivi des notifications · TuniCraft',
    loadComponent: () => import('./notifications/pages/admin-suivi').then((m) => m.AdminSuivi) },
  { path: 'admin/modeles', canActivate: [role('ADMIN')], title: 'Modèles de messages · TuniCraft',
    loadComponent: () => import('./notifications/pages/admin-modeles').then((m) => m.AdminModeles) },
  { path: 'admin/simulation', canActivate: [role('ADMIN')], title: 'Simuler un événement · TuniCraft',
    loadComponent: () => import('./notifications/pages/admin-simulation').then((m) => m.AdminSimulation) },
  { path: '**', redirectTo: 'boutique' },
];
