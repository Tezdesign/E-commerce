import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import Keycloak from 'keycloak-js';

import { ProduitsSimilaires } from './similaires';

function afficher(client: boolean) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: Keycloak, useValue: { hasRealmRole: () => client } },
    ],
  });
  const fixture = TestBed.createComponent(ProduitsSimilaires);
  fixture.componentRef.setInput('produitId', '7');
  fixture.detectChanges();
  return { fixture, http: TestBed.inject(HttpTestingController) };
}

describe('ProduitsSimilaires', () => {
  it('note la consultation du client et suit le changement de produit', () => {
    const { fixture, http } = afficher(true);
    expect(http.expectOne('/commun/consultations').request.body).toEqual({ produitId: 7 });
    http.expectOne('/commun/recommandations/produits/7').flush([{ produitId: 8, nom: 'Jarre', prix: 1, images: [], categorieNom: 'Poterie', noteMoyenne: null }]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Jarre');

    fixture.componentRef.setInput('produitId', '8');
    fixture.detectChanges();
    expect(http.expectOne('/commun/consultations').request.body).toEqual({ produitId: 8 });
    http.expectOne('/commun/recommandations/produits/8').flush([]);
  });

  it('ne note rien pour un visiteur, et ne montre rien si le service est en panne', () => {
    const { fixture, http } = afficher(false);
    http.expectNone('/commun/consultations');
    http.expectOne('/commun/recommandations/produits/7').flush({}, { status: 503, statusText: 'Down' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('section')).toBeNull();
  });
});
