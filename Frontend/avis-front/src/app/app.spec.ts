import { lireJeton } from './core/auth.service';
import { messageErreur } from './core/avis-api.service';
import { HttpErrorResponse } from '@angular/common/http';
import { dateRelative, nombreAvisTexte, noteTexte, pourcentage } from './shared/format';

describe('format', () => {
  const maintenant = new Date('2026-12-19T12:00:00Z');

  it('affiche une date relative en français', () => {
    expect(dateRelative('2026-12-19T11:59:30Z', maintenant)).toBe("à l'instant");
    expect(dateRelative('2026-12-19T09:00:00Z', maintenant)).toBe('il y a 3 h');
    expect(dateRelative('2026-12-18T11:00:00Z', maintenant)).toBe('hier');
    expect(dateRelative(null, maintenant)).toBe('');
  });

  it('distingue « pas de note » d\'une mauvaise note', () => {
    expect(noteTexte(null)).toBe('–');
    expect(noteTexte(4.67)).toBe('4,7');
    expect(noteTexte(5)).toBe('5,0');
    expect(nombreAvisTexte(0)).toBe('Aucun avis');
    expect(nombreAvisTexte(1)).toBe('1 avis');
    expect(pourcentage(0, 0)).toBe(0);
    expect(pourcentage(1, 3)).toBe(33);
  });
});

describe('jeton', () => {
  const encoder = (o: object) => {
    const octets = new TextEncoder().encode(JSON.stringify(o));
    return 'x.' + btoa(String.fromCharCode(...octets)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '') + '.y';
  };

  it('lit les accents et refuse un jeton expiré ou illisible', () => {
    expect(lireJeton(encoder({ sub: '1', given_name: 'Élyès', exp: 2000 }), 1_000_000)).toMatchObject({ given_name: 'Élyès' });
    expect(lireJeton(encoder({ sub: '1', exp: 999 }), 1_000_000)).toBeNull();
    expect(lireJeton('nimporte quoi')).toBeNull();
  });
});

describe('messageErreur', () => {
  it('montre le message métier du backend, même pour un 403', () => {
    const refus = new HttpErrorResponse({ status: 403, error: { detail: 'Seul un client qui a reçu ce produit…' } });
    expect(messageErreur(refus)).toBe('Seul un client qui a reçu ce produit…');
    expect(messageErreur(new HttpErrorResponse({ status: 403 }))).toContain('rôle insuffisant');
    expect(messageErreur(new HttpErrorResponse({ status: 0 }))).toContain('injoignable');
  });
});
