/** Types identiques aux DTO du microservice (NotificationResponse, ModeleResponse, PageResponse). */

export type TypeNotification =
  | 'COMMANDE_PAYEE'
  | 'COMMANDE_A_PREPARER'
  | 'COMMANDE_ANNULEE'
  | 'LIVRAISON_AFFECTEE'
  | 'LIVRAISON_COLLECTEE'
  | 'LIVRAISON_EN_COURS'
  | 'LIVRAISON_LIVREE'
  | 'LIVRAISON_ECHEC'
  | 'LIVRAISON_ANNULEE'
  | 'LIVREUR_COLIS_AFFECTE'
  | 'LIVREUR_COLIS_ANNULE'
  | 'SUGGESTION_PRETE'
  | 'STOCK_BAS'
  | 'PRODUIT_RETIRE';

export type StatutNotification = 'EN_ATTENTE' | 'DISPONIBLE' | 'ECHEC';

export interface Notification {
  id: number;
  destinataireId: string;
  commandeId: number | null;
  type: TypeNotification;
  titre: string | null;
  contenu: string | null;
  statut: StatutNotification;
  motifEchec: string | null;
  lue: boolean;
  dateCreation: string;
  dateLecture: string | null;
}

/** Préférences de l'utilisateur connecté. */
export interface Preferences {
  suggestions: boolean;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Modele {
  id: number;
  code: TypeNotification;
  titreModele: string;
  contenuModele: string;
  actif: boolean;
  dateModification: string;
}

export interface ModeleRequest {
  code: TypeNotification;
  titreModele: string;
  contenuModele: string;
  actif: boolean;
}

export interface SimulationRequest {
  type: TypeNotification;
  destinataireIds: string[];
  commandeId: number | null;
  donnees: Record<string, string>;
}

export interface SimulationResponse {
  evenementId: string;
  routingKey: string;
  mode: 'rabbitmq' | 'direct';
}

/** Libellé, icône et famille de chaque type (affichage). */
export const TYPES: Record<TypeNotification, { libelle: string; icone: string; famille: 'commande' | 'livraison' | 'alerte' | 'suggestion' }> = {
  COMMANDE_PAYEE: { libelle: 'Commande payée', icone: '💳', famille: 'commande' },
  COMMANDE_A_PREPARER: { libelle: 'Commande à préparer', icone: '🧺', famille: 'commande' },
  COMMANDE_ANNULEE: { libelle: 'Commande annulée', icone: '✖', famille: 'alerte' },
  LIVRAISON_AFFECTEE: { libelle: 'Livreur affecté', icone: '🧾', famille: 'livraison' },
  LIVRAISON_COLLECTEE: { libelle: 'Colis récupéré', icone: '📦', famille: 'livraison' },
  LIVRAISON_EN_COURS: { libelle: 'Colis en route', icone: '🚚', famille: 'livraison' },
  LIVRAISON_LIVREE: { libelle: 'Colis livré', icone: '✅', famille: 'livraison' },
  LIVRAISON_ECHEC: { libelle: 'Livraison échouée', icone: '⚠', famille: 'alerte' },
  LIVRAISON_ANNULEE: { libelle: 'Livraison annulée', icone: '✖', famille: 'alerte' },
  LIVREUR_COLIS_AFFECTE: { libelle: 'Colis à livrer', icone: '📦', famille: 'livraison' },
  LIVREUR_COLIS_ANNULE: { libelle: 'Colis retiré', icone: '✖', famille: 'alerte' },
  SUGGESTION_PRETE: { libelle: 'Suggestion de produits', icone: '💡', famille: 'suggestion' },
  STOCK_BAS: { libelle: 'Stock bas', icone: '📉', famille: 'alerte' },
  PRODUIT_RETIRE: { libelle: 'Produit retiré', icone: '🚫', famille: 'alerte' },
};

export const LISTE_TYPES = Object.keys(TYPES) as TypeNotification[];
