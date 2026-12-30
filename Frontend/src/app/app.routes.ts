import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import Keycloak from 'keycloak-js';

import { MesAvis } from './avis/mes-avis';
import { AdminModeration } from './avis/moderation';
import { Artisan } from './avis/reputation';
import { Boutique } from './boutique';
import { Categories } from './categories';
import { TableauArtisan } from './commun/tableau-artisan';
import { DetailProduit } from './detail-produit';
import { PageLivraison } from './livraison/page';
import { TableauLivraisons } from './livraison/tableau';
import { MesCommandes } from './mes-commandes';
import { MesFactures } from './mes-factures';
import { MesProduits } from './mes-produits';
import { Panne } from './panne';
import { Transactions } from './transactions';

// confort seulement : les droits sont verifies par le microservice
const role = (...noms: string[]): CanActivateFn => () => {
  const keycloak = inject(Keycloak);
  return noms.some((nom) => keycloak.hasRealmRole(nom)) || inject(Router).parseUrl('/boutique');
};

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
  { path: 'mes-avis', component: MesAvis, canActivate: [role('CLIENT')], title: 'Mes avis · TuniCraft' },
  { path: 'ma-reputation', component: Artisan, canActivate: [role('ARTISAN')], title: 'Ma réputation · TuniCraft' },
  { path: 'admin/avis', component: AdminModeration, canActivate: [role('ADMIN')], title: 'Modération des avis · TuniCraft' },
  { path: 'mes-ventes', component: TableauArtisan, canActivate: [role('ARTISAN')], title: 'Mes ventes · TuniCraft' },
  { path: 'mes-produits', component: MesProduits, canActivate: [role('ARTISAN')], title: 'Mes produits · TuniCraft' },
  { path: 'categories', component: Categories, canActivate: [role('ADMIN')], title: 'Catégories · TuniCraft' },
  // pas « /commandes » : ce chemin est celui de l'API (proxy.conf.json)
  { path: 'mes-commandes', component: MesCommandes, canActivate: [connecte], title: 'Mes commandes · TuniCraft' },
  // pas « /factures » ni « /paiements » : ces chemins sont ceux de l'API
  { path: 'mes-factures', component: MesFactures, canActivate: [role('CLIENT', 'ADMIN')], title: 'Factures · TuniCraft' },
  { path: 'transactions', component: Transactions, canActivate: [role('CLIENT', 'ADMIN')], title: 'Paiements · TuniCraft' },
  { path: 'tableau-paiements', canActivate: [role('CLIENT', 'ADMIN')], title: 'Tableau de bord des paiements · TuniCraft',
    loadComponent: () => import('./tableau-paiements').then((m) => m.TableauPaiements) },
  { path: 'admin/panne', component: Panne, canActivate: [role('ADMIN')], title: 'Simulation de panne · TuniCraft' },
  { path: 'tableau-livraisons', component: TableauLivraisons, canActivate: [role('ADMIN', 'LIVREUR')], title: 'Tableau des livraisons · TuniCraft' },
  { path: 'livraisons', component: PageLivraison, data: { key: 'livraisons' }, canActivate: [role('ADMIN', 'LIVREUR')], title: 'Livraisons · TuniCraft' },
  { path: 'tournees', component: PageLivraison, data: { key: 'tournees' }, canActivate: [role('ADMIN', 'LIVREUR')], title: 'Tournées · TuniCraft' },
  { path: 'livreurs', component: PageLivraison, data: { key: 'livreurs' }, canActivate: [role('ADMIN', 'LIVREUR')], title: 'Livreurs · TuniCraft' },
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
