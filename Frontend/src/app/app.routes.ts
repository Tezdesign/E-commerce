import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import Keycloak from 'keycloak-js';

import { Boutique } from './boutique';
import { Categories } from './categories';
import { DetailProduit } from './detail-produit';
import { MesProduits } from './mes-produits';

// confort seulement : les droits sont verifies par le microservice
const role = (nom: string): CanActivateFn => () =>
  inject(Keycloak).hasRealmRole(nom) || inject(Router).parseUrl('/boutique');

export const routes: Routes = [
  { path: 'boutique', component: Boutique, title: 'Boutique · TuniCraft' },
  { path: 'boutique/:id', component: DetailProduit, title: 'Produit · TuniCraft' },
  { path: 'mes-produits', component: MesProduits, canActivate: [role('ARTISAN')], title: 'Mes produits · TuniCraft' },
  { path: 'categories', component: Categories, canActivate: [role('ADMIN')], title: 'Catégories · TuniCraft' },
  { path: '**', redirectTo: 'boutique' },
];
