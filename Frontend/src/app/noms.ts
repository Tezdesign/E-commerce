// Noms lisibles à la place des identifiants, fournis par le service commun
import { httpResource } from '@angular/common/http';

/** Sans nom connu : le début et la fin de l'identifiant (les comptes de test ne diffèrent que par la fin). */
export const abrege = (id: string) => (id.length > 12 ? `${id.slice(0, 4)}…${id.slice(-4)}` : id);

/** À appeler dans un composant. Service commun arrêté : on retombe sur les numéros. */
export function lireNoms() {
  const noms = httpResource<{ clients: Record<string, string>; commandes: Record<string, string> }>(() => '/commun/noms');
  return {
    client: (id: string) => (noms.hasValue() && noms.value().clients?.[id]) || abrege(id),
    commande: (id: string) => (noms.hasValue() && noms.value().commandes?.[id]) || `Commande n° ${id}`,
    recharger: () => noms.reload(),
  };
}
