/**
 * Adresses utilisées par le front.
 * - apiUrl : la Gateway de l'équipe (8085), seul point d'entrée. Elle route /api/... vers Notifications.
 */
export const CONFIG = {
  apiUrl: 'http://localhost:8085',
  /** Fréquence de rafraîchissement du compteur de la cloche (ms). */
  rafraichissementMs: 10000,
};
