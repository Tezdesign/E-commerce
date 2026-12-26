import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import Keycloak from 'keycloak-js';

import { PanierService } from './panier';

describe('PanierService', () => {
  it('ajoute 1 à la quantité déjà dans le panier', () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Keycloak, useValue: { authenticated: true, hasRealmRole: () => true } },
      ],
    });
    const panier = TestBed.inject(PanierService);
    const http = TestBed.inject(HttpTestingController);

    panier.ajouter(8);
    http.expectOne('/paniers/me').flush({ lignes: [{ produitId: 8, nomProduit: 'Assiette', prixUnitaire: 25.5, quantite: 2 }] });
    const ajout = http.expectOne('/paniers/me/lignes');

    expect(ajout.request.body).toEqual({ produitId: 8, quantite: 3 });
    http.verify();
  });
});
