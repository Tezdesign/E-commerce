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
});
