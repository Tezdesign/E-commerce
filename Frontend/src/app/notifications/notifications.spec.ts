import { apercu, dateRelative } from './shared/format';
import { TYPES, LISTE_TYPES } from './core/models';

describe('format', () => {
  const maintenant = new Date('2026-12-19T12:00:00Z');

  it('affiche une date relative en français', () => {
    expect(dateRelative('2026-12-19T11:59:30Z', maintenant)).toBe("à l'instant");
    expect(dateRelative('2026-12-19T11:55:00Z', maintenant)).toBe('il y a 5 min');
    expect(dateRelative('2026-12-19T09:00:00Z', maintenant)).toBe('il y a 3 h');
    expect(dateRelative('2026-12-18T11:00:00Z', maintenant)).toBe('hier');
    expect(dateRelative(null, maintenant)).toBe('');
  });

  it('remplace les variables comme TemplateRenderer côté backend', () => {
    expect(apercu('Commande {{numeroCommande}} payée', { numeroCommande: 'CMD-1' })).toBe('Commande CMD-1 payée');
    expect(apercu('Colis {{ codeSuivi }}', { codeSuivi: 'LIV-9' })).toBe('Colis LIV-9');
    expect(apercu('Inconnue {{x}}', {})).toBe('Inconnue {{x}}');
  });

  it('connaît les 11 types d\'événements du backend', () => {
    expect(LISTE_TYPES.length).toBe(11);
    expect(TYPES.LIVRAISON_LIVREE.famille).toBe('livraison');
  });
});
