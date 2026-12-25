/** Memes noms et memes champs que les DTO du microservice Paiement */

export type MethodePaiement = 'CARTE_BANCAIRE' | 'E_DINAR' | 'VIREMENT';

export type StatutTransaction =
  | 'EN_ATTENTE'
  | 'REUSSIE'
  | 'REFUSEE'
  | 'REMBOURSEE_PARTIELLEMENT'
  | 'REMBOURSEE';

export const STATUTS: StatutTransaction[] = [
  'REUSSIE',
  'EN_ATTENTE',
  'REFUSEE',
  'REMBOURSEE_PARTIELLEMENT',
  'REMBOURSEE',
];

export const LIBELLES_STATUT: Record<StatutTransaction, string> = {
  REUSSIE: 'Réussie',
  EN_ATTENTE: 'En attente',
  REFUSEE: 'Refusée',
  REMBOURSEE_PARTIELLEMENT: 'Remboursée en partie',
  REMBOURSEE: 'Remboursée',
};

export const LIBELLES_METHODE: Record<MethodePaiement, string> = {
  CARTE_BANCAIRE: 'Carte bancaire',
  E_DINAR: 'e-Dinar',
  VIREMENT: 'Virement',
};

export interface PaiementRequest {
  commandeId: string;
  clientId: string;
  montant: number;
  methode: MethodePaiement;
}

export interface Transaction {
  id: number;
  commandeId: string;
  clientId: string;
  montant: number;
  devise: string;
  methode: MethodePaiement;
  statut: StatutTransaction;
  referenceExterne: string | null;
  cleIdempotence: string;
  dateCreation: string;
}

export interface Facture {
  id: number;
  numero: string;
  transactionId: number;
  commandeId: string;
  clientId: string;
  montantHT: number;
  tva: number;
  montantTTC: number;
  dateEmission: string;
}

export interface Remboursement {
  id: number;
  transactionId: number;
  montant: number;
  motif: string;
  statut: string;
  date: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Erreur au format RFC 9457 (application/problem+json) renvoyee par Paiement */
export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
  message?: string;
  errors?: Record<string, string>;
}

export interface Sante {
  status: 'UP' | 'DOWN' | string;
  components?: Record<string, { status: string; details?: Record<string, unknown> }>;
}
