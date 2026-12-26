import { resumer } from './tableau-paiements';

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
    expect(r.jours.map((j) => j.valeur)).toEqual([30, 0, 0, 0, 0, 0, 30]);
    expect(r.methodes.find((m) => m.nom === 'E-dinar')?.valeur).toBe(5);
  });

  it('ne divise pas par zéro sans paiement', () => {
    const r = resumer([], [], new Date(2026, 11, 26));
    expect(r.net).toBe(0);
    expect(r.reussite).toBeNull();
  });
});
