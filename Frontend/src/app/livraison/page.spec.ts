import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import Keycloak from 'keycloak-js';

import { PageLivraison } from './page';

describe('PageLivraison', () => {
  it('ne montre au livreur que les gestes de terrain, sur ses livraisons', async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { data: { key: 'livraisons' } } } },
        { provide: Keycloak, useValue: { hasRealmRole: (r: string) => r === 'LIVREUR', tokenParsed: { preferred_username: 'livreur' } } },
      ],
    });
    const fixture = TestBed.createComponent(PageLivraison);
    TestBed.inject(HttpTestingController)
      .expectOne('/api/livraisons')
      .flush([
        { id: 1, statut: 'A_AFFECTER' },
        { id: 2, statut: 'AFFECTEE', tournee: { livreur: { compte: 'Livreur' } } },
        { id: 3, statut: 'AFFECTEE', tournee: { livreur: { compte: 'autre' } } },
      ]);
    fixture.detectChanges();

    const boutons = [...fixture.nativeElement.querySelectorAll('button')].map((b: any) => b.textContent.trim());
    expect(boutons).toEqual(['Collecter']);

    const badges = [...fixture.nativeElement.querySelectorAll('.badge')].map((b: any) => [b.dataset.s, b.textContent]);
    // à l'écran en français ; data-s garde le code, qui donne la couleur
    expect(badges[0]).toEqual(['A_AFFECTER', 'À affecter']);
  });
});
