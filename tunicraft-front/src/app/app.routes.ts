import { Routes } from '@angular/router';
import { adminGuard, authGuard } from './core/admin.guard';

/*
 * Les adresses des pages (transactions, facturation, admin/panne) sont differentes des chemins
 * de l'API (/paiements, /factures, /simulation) : sinon, en rechargeant la page,
 * le proxy enverrait la requete au backend au lieu d'Angular.
 */
export const routes: Routes = [
  {
    path: 'login',
    title: 'Connexion · TuniCraft Paiement',
    loadComponent: () => import('./pages/login').then((m) => m.Login),
  },
  {
    path: '',
    canActivateChild: [authGuard],
    children: [
  {
    path: '',
    title: 'Tableau de bord · TuniCraft Paiement',
    loadComponent: () => import('./pages/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'payer',
    title: 'Payer une commande · TuniCraft Paiement',
    loadComponent: () => import('./pages/payer').then((m) => m.Payer),
  },
  {
    path: 'transactions',
    title: 'Transactions · TuniCraft Paiement',
    loadComponent: () => import('./pages/paiements').then((m) => m.Paiements),
  },
  {
    path: 'transactions/:id',
    title: 'Détail du paiement · TuniCraft Paiement',
    loadComponent: () => import('./pages/paiement-detail').then((m) => m.PaiementDetail),
  },
  {
    path: 'facturation',
    title: 'Factures · TuniCraft Paiement',
    loadComponent: () => import('./pages/factures').then((m) => m.Factures),
  },
  {
    path: 'admin/panne',
    title: 'Simulation de panne · TuniCraft Paiement',
    canActivate: [adminGuard],
    loadComponent: () => import('./pages/simulation').then((m) => m.Simulation),
  },
    ],
  },
  { path: '**', redirectTo: '' },
];
