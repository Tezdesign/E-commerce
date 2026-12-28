/** Date relative en français : « à l'instant », « il y a 5 min », « il y a 2 h », sinon la date. */
export function dateRelative(iso: string | null, maintenant: Date = new Date()): string {
  if (!iso) return '';
  const date = new Date(iso);
  const secondes = Math.round((maintenant.getTime() - date.getTime()) / 1000);
  if (secondes < 60) return "à l'instant";
  const minutes = Math.floor(secondes / 60);
  if (minutes < 60) return `il y a ${minutes} min`;
  const heures = Math.floor(minutes / 60);
  if (heures < 24) return `il y a ${heures} h`;
  const jours = Math.floor(heures / 24);
  if (jours === 1) return 'hier';
  if (jours < 7) return `il y a ${jours} jours`;
  return date.toLocaleDateString('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' });
}

/** 4.67 -> « 4,7 » ; null -> « – » */
export function noteTexte(moyenne: number | null): string {
  return moyenne === null ? '–' : moyenne.toLocaleString('fr-FR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}

export function nombreAvisTexte(n: number): string {
  return n === 0 ? 'Aucun avis' : n === 1 ? '1 avis' : `${n.toLocaleString('fr-FR')} avis`;
}

/** Largeur d'une barre de la répartition, en %. */
export function pourcentage(nombre: number, total: number): number {
  return total === 0 ? 0 : Math.round((nombre / total) * 100);
}
