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

/** Remplace {{variable}} par sa valeur : même règle que TemplateRenderer côté backend (aperçu). */
export function apercu(modele: string, variables: Record<string, string>): string {
  return modele.replace(/\{\{\s*(\w+)\s*\}\}/g, (tout, nom: string) => variables[nom] ?? tout);
}
