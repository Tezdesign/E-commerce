import { activite, courbe, meilleurs, plafond, resumer, variation } from './tableau-paiements';

describe('resumer', () => {
  const paiement = (montant: number, statut: any, dateCreation = '2026-12-26T10:00:00') => ({
    montant,
    statut,
    methode: 'E_DINAR' as const,
    dateCreation,
  });

  it('retire les remboursements de l’encaissé et ignore les paiements non reçus', () => {
    const r = resumer(
      [
        paiement(10, 'REUSSIE'),
        paiement(20, 'REMBOURSEE'),
        paiement(30, 'REMBOURSEE_PARTIELLEMENT', '2026-12-20T23:59:00'),
        paiement(40, 'REFUSEE'),
        paiement(50, 'EN_ATTENTE'),
      ],
      [{ montant: 5 }],
      new Date(2026, 11, 26),
    );
    expect(r.net).toBe(35); // 10 + 20 + 30 - 20 - 5
    expect(r.rembourse).toBe(25);
    expect(r.reussite).toBe(75); // 3 reçus sur 4 décidés
    expect(r.moyen).toBe(20); // 60 reçus en 3 paiements
    expect(r.nombreDuJour).toBe(4);
    expect(r.methodes.find((m) => m.nom === 'E-dinar')?.valeur).toBe(5);
  });

  it('ne divise pas par zéro sans paiement', () => {
    const r = resumer([], [], new Date(2026, 11, 26));
    expect(r.net).toBe(0);
    expect(r.reussite).toBeNull();
  });

  it('range les montants reçus par jour et par heure', () => {
    const l = [paiement(10, 'REUSSIE'), paiement(30, 'REUSSIE', '2026-12-20T23:59:00'), paiement(40, 'REFUSEE')];
    const maintenant = new Date(2026, 11, 26);
    expect(activite(l, '7', maintenant).map((j) => j.valeur)).toEqual([30, 0, 0, 0, 0, 0, 10]);
    expect(activite(l, '14', maintenant)).toHaveLength(14);
    expect(activite(l, 'jour', maintenant)[10]).toEqual({ nom: '10 h', valeur: 10 });
  });

  it('classe les clients par montant reçu', () => {
    const p = (montant: number, clientId: string, statut = 'REUSSIE') => ({ ...paiement(montant, statut), clientId, commandeId: '1' });
    expect(meilleurs([p(10, 'a'), p(5, 'b'), p(8, 'b'), p(99, 'c', 'REFUSEE')], 'clientId')).toEqual([
      { nom: 'b', valeur: 13 },
      { nom: 'a', valeur: 10 },
    ]);
  });

  it('compare deux périodes et garde la courbe au-dessus de zéro', () => {
    expect(variation(150, 100)).toBe(50);
    expect(variation(10, 0)).toBeNull();
    expect(plafond(1270)).toBe(2000);
    expect(plafond(0)).toBe(1);
    expect(courbe([0, 10], 10)).toBe('M0 100 C50 100 50 10 100 10');
  });
});
