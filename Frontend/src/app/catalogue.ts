// Types et outils communs de l'API du microservice Catalogue (via la gateway)
export const API = '/catalogue';

export interface Categorie {
  id: number;
  nom: string;
  description?: string;
}

export interface Produit {
  id: number;
  nom: string;
  description?: string;
  prix: number;
  images: string[];
  categorieId: number;
  categorieNom: string;
  artisanId: string;
  adresseAtelier?: string | null; // où le livreur prend le colis
  quantiteDisponible: number;
  statut: 'ACTIF' | 'MASQUE';
  dateCreation: string;
  seuilAlerte: number | null; // fourni par /produits/mes-produits
}

export interface PageProduits {
  content: Produit[];
  page: { number: number; totalPages: number; totalElements: number };
}

export function messageErreur(e: { status: number; error?: { detail?: string; message?: string } }) {
  return e.error?.detail ?? e.error?.message ?? `Erreur ${e.status}`;
}
