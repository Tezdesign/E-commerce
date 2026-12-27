/** Types identiques aux DTO du microservice. */

export type StatutAvis = 'PUBLIE' | 'EN_MODERATION' | 'MASQUE';
export type TriAvis = 'RECENTS' | 'MEILLEURES_NOTES' | 'MOINS_BONNES_NOTES';
export type MotifSignalement = 'INJURIEUX' | 'HORS_SUJET' | 'PUBLICITE' | 'FAUX_AVIS' | 'AUTRE';

export interface Avis {
  id: number;
  produitId: number;
  produitNom: string | null;
  auteur: string;
  deMoi: boolean;
  note: number;
  titre: string | null;
  commentaire: string;
  statut: StatutAvis;
  dateCreation: string;
  dateModification: string | null;
  /** Seulement pour l'auteur et l'administrateur */
  clientId: string | null;
  commandeId: number | null;
  /** Seulement pour l'administrateur */
  signalementsOuverts: number | null;
}

export interface AvisSaisi {
  note: number;
  titre: string;
  commentaire: string;
}

export interface NoteProduit {
  produitId: number;
  nom: string | null;
  artisanId: string | null;
  moyenne: number | null;
  nombreAvis: number;
}

export interface NoteDetail {
  produitId: number;
  produitNom: string | null;
  moyenne: number | null;
  nombreAvis: number;
  repartition: Record<string, number>;
}

export interface NoteArtisan {
  artisanId: string;
  moyenne: number | null;
  nombreAvis: number;
}

export interface Signalement {
  id: number;
  avisId: number;
  motif: MotifSignalement;
  precisions: string | null;
  statut: 'OUVERT' | 'ACCEPTE' | 'REJETE';
  date: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface EtatSimulation {
  commandesEnPanne: boolean;
  rabbitActif: boolean;
  achats: { clientId: string; produitId: number; commandeId: number }[];
  evenements: { cle: string; contenu: string; creeLe: string; publie: boolean }[];
}

export const MOTIFS: Record<MotifSignalement, string> = {
  INJURIEUX: 'Propos injurieux',
  HORS_SUJET: 'Hors sujet',
  PUBLICITE: 'Publicité',
  FAUX_AVIS: 'Faux avis',
  AUTRE: 'Autre raison',
};

export const STATUTS: Record<StatutAvis, string> = {
  PUBLIE: 'Publié',
  EN_MODERATION: 'En modération',
  MASQUE: 'Masqué',
};
