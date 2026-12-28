import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import Keycloak from 'keycloak-js';

import { AvisProduit } from './avis-produit';

const vide = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

function afficher(client: boolean) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: Keycloak, useValue: { authenticated: client, hasRealmRole: () => client } },
    ],
  });
  const fixture = TestBed.createComponent(AvisProduit);
  fixture.componentRef.setInput('produitId', '7');
  fixture.detectChanges();
  const http = TestBed.inject(HttpTestingController);
  // produit créé avant l'arrivée d'Avis : la note répond 404
  http.expectOne('/api/produits/7/note').flush({}, { status: 404, statusText: 'Not Found' });
  http.expectOne((r) => r.url === '/api/avis').flush(vide);
  if (client) http.expectOne((r) => r.url === '/api/avis/me').flush(vide);
  fixture.detectChanges();
  return fixture.nativeElement as HTMLElement;
}

describe('AvisProduit', () => {
  it('laisse un client noter un produit encore inconnu du service Avis', () => {
    expect(afficher(true).querySelector('app-avis-formulaire')).not.toBeNull();
  });

  it('ne propose pas de formulaire à un visiteur', () => {
    const page = afficher(false);
    expect(page.querySelector('app-avis-formulaire')).toBeNull();
    expect(page.textContent).toContain('Connectez-vous');
  });
});
