import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import Keycloak from 'keycloak-js';

import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), { provide: Keycloak, useValue: { hasRealmRole: () => false } }],
    }).compileComponents();
  });

  it('propose la connexion à un visiteur', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Se connecter');
    expect(fixture.nativeElement.querySelector('app-cloche')).toBeNull();
  });

  // le menu a été regroupé : aucun écran de l'admin ne doit avoir disparu
  it('garde tous les écrans de l\'admin dans les menus', async () => {
    TestBed.overrideProvider(Keycloak, { useValue: { hasRealmRole: (r: string) => r === 'ADMIN' } });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const liens = [...fixture.nativeElement.querySelectorAll('header a')].map((a) => a.getAttribute('href'));
    expect(liens.sort()).toEqual([
      '/admin/avis', '/admin/modeles', '/admin/panne', '/admin/simulation', '/admin/suivi',
      '/boutique', '/categories', '/livraisons', '/livreurs', '/mes-factures', '/tableau-livraisons', '/tableau-paiements', '/tournees',
      '/transactions',
    ]);
  });
});
