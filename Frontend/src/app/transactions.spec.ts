import { resteRemboursable } from './transactions';

describe('resteRemboursable', () => {
  it('retire les remboursements déjà faits, au millime', () => {
    expect(resteRemboursable({ montant: 25.5, statut: 'REUSSIE' }, [])).toBe(25.5);
    expect(resteRemboursable({ montant: 0.3, statut: 'REMBOURSEE_PARTIELLEMENT' }, [{ montant: 0.1 }])).toBe(0.2);
  });

  it('ne rembourse rien tant que l’argent n’est pas reçu', () => {
    expect(resteRemboursable({ montant: 25.5, statut: 'EN_ATTENTE' }, [])).toBe(0);
    expect(resteRemboursable({ montant: 25.5, statut: 'REFUSEE' }, [])).toBe(0);
  });
});
