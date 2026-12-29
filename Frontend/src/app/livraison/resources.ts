// Repris du front de Houssem : colonnes, champs et boutons de chaque page
export type Row = Record<string, any>;
export interface Field { key: string; label: string; type?: 'number' | 'date' | 'select'; options?: string[]; from?: 'livreurs' | 'tournees'; optional?: boolean; createOnly?: boolean; }
export interface Action { label: string; path: string; when: string[]; admin?: boolean; method?: 'post' | 'patch'; param?: Field; query?: string; }
export interface Resource {
  title: string; one: string; statuses: string[]; columns: [string, (r: Row) => string][];
  fields: Field[]; actions: Action[];
  createUrl?: (v: Row) => string; updateUrl: (id: number, v: Row) => string; deleteUrl: (id: number) => string;
}
// affichage seulement : les valeurs envoyées au service restent les codes
export const LIBELLES_STATUT: Record<string, string> = {
  A_AFFECTER: 'À affecter', AFFECTEE: 'Affectée', COLLECTEE: 'Collectée', EN_COURS: 'En cours', LIVREE: 'Livrée',
  ECHEC: 'Échec', ANNULEE: 'Annulée', PLANIFIEE: 'Planifiée', TERMINEE: 'Terminée',
  DISPONIBLE: 'Disponible', EN_TOURNEE: 'En tournée', HORS_SERVICE: 'Hors service',
};

const nom = (l?: Row) => l ? `${l['prenom']} ${l['nom']}` : '—';
const tournee: Field = { key: 'tourneeId', label: 'Tournée planifiée', type: 'select', from: 'tournees' };
const livreur: Field = { key: 'livreurId', label: 'Livreur', type: 'select', from: 'livreurs' };
const dispo = (label: string, statut: string): Action =>
  ({ label, path: 'disponibilite', method: 'patch', query: `statut=${statut}`, when: ['DISPONIBLE', 'EN_TOURNEE', 'HORS_SERVICE'].filter(s => s !== statut) });

export const RESOURCES: Record<string, Resource> = {
  livraisons: {
    title: 'Livraisons', one: 'livraison',
    statuses: ['A_AFFECTER', 'AFFECTEE', 'COLLECTEE', 'EN_COURS', 'LIVREE', 'ECHEC', 'ANNULEE'],
    columns: [['Code de suivi', r => r['codeSuivi']], ['Commande', r => '#' + r['commandeId']], ['Destinataire', r => `${r['destinataireNom']} · ${r['destinataireTelephone']}`], ['Trajet', r => `${r['adresseCollecte']} → ${r['adresseLivraison']}`], ['Tournée', r => r['tournee']?.zone ?? '—']],
    fields: [{ key: 'commandeId', label: 'Numéro de commande', type: 'number' }, { key: 'adresseCollecte', label: 'Adresse de collecte' }, { key: 'adresseLivraison', label: 'Adresse de livraison' }, { key: 'destinataireNom', label: 'Destinataire' }, { key: 'destinataireTelephone', label: 'Téléphone' }],
    actions: [
      { label: 'Affecter', path: 'affecter', when: ['A_AFFECTER'], admin: true, param: tournee },
      { label: 'Collecter', path: 'collecter', when: ['AFFECTEE'] },
      { label: 'Démarrer', path: 'demarrer', when: ['COLLECTEE'] },
      { label: 'Confirmer', path: 'confirmer', when: ['EN_COURS'], param: { key: 'code', label: 'Code de confirmation' } },
      { label: 'Signaler un échec', path: 'echec', when: ['EN_COURS'] },
      { label: 'Annuler la livraison', path: 'annuler', when: ['A_AFFECTER', 'AFFECTEE'], admin: true },
    ],
    // pas d'ajout : la livraison se crée quand la commande est payée
    updateUrl: id => `livraisons/modiferLivraison/${id}`,
    deleteUrl: id => `livraisons/supprimeLivraison/${id}`,
  },
  tournees: {
    title: 'Tournées', one: 'tournée', statuses: ['PLANIFIEE', 'EN_COURS', 'TERMINEE'],
    columns: [['Date', r => r['date']], ['Zone', r => r['zone']], ['Livreur', r => nom(r['livreur'])]],
    fields: [{ key: 'date', label: 'Date', type: 'date' }, { key: 'zone', label: 'Zone' }, livreur],
    actions: [{ label: 'Démarrer', path: 'demarrer', when: ['PLANIFIEE'] }, { label: 'Terminer', path: 'terminer', when: ['EN_COURS'] }],
    createUrl: v => `tournees/livreur/${v['livreurId']}`,
    updateUrl: (id, v) => `tournees/${id}/livreur/${v['livreurId']}`,
    deleteUrl: id => `tournees/${id}`,
  },
  livreurs: {
    title: 'Livreurs', one: 'livreur', statuses: ['DISPONIBLE', 'EN_TOURNEE', 'HORS_SERVICE'],
    columns: [['Nom', nom], ['Téléphone', r => r['telephone']], ['Véhicule', r => r['vehicule'] || '—'], ['Zones', r => r['zones'] || '—'], ['Compte', r => r['compte'] || '—']],
    fields: [{ key: 'prenom', label: 'Prénom' }, { key: 'nom', label: 'Nom' }, { key: 'telephone', label: 'Téléphone' }, { key: 'vehicule', label: 'Véhicule', optional: true }, { key: 'zones', label: 'Zones', optional: true }, { key: 'compte', label: 'Compte de connexion', optional: true }, { key: 'statut', label: 'Statut', type: 'select', options: ['DISPONIBLE', 'EN_TOURNEE', 'HORS_SERVICE'], createOnly: true }],
    actions: [dispo('Rendre disponible', 'DISPONIBLE'), dispo('Mettre hors service', 'HORS_SERVICE')],
    createUrl: () => 'livreurs', updateUrl: id => `livreurs/${id}`, deleteUrl: id => `livreurs/${id}`,
  },
};
