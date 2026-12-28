import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import Keycloak from 'keycloak-js';

import { MesCommandes } from './mes-commandes';

describe('MesCommandes', () => {
  it('montre le code et masque « Annuler » une fois le colis collecté', async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Keycloak, useValue: { authenticated: true, hasRealmRole: () => true } },
      ],
    });
    const fixture = TestBed.createComponent(MesCommandes);
    const http = TestBed.inject(HttpTestingController);
    const rendre = async () => {
      fixture.detectChanges();
      await new Promise((r) => setTimeout(r));
      fixture.detectChanges();
    };

    await rendre();
    const commande = { statut: 'PAYEE', montantTotal: 5, adresseLivraison: 'Tunis', lignes: [] };
    http.expectOne((r) => r.url === '/commandes').flush({ content: [{ ...commande, id: 7, colisCollecte: true }] });
    await rendre();
    http.expectOne('/api/livraisons/commande/7/code').flush({ codeSuivi: 'LIV-1', codeConfirmation: '482913' });
    await rendre();

    const texte = fixture.nativeElement.textContent;
    expect(texte).toContain('482913');
    expect(texte).toContain('ne peut plus être annulée');
    expect(fixture.nativeElement.querySelector('button')).toBeNull();
  });
});
