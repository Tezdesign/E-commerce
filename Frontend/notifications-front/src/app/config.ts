/**
 * Adresses utilisées par le front.
 * - apiUrl : la Gateway de l'équipe (8085), seul point d'entrée. Elle route /api/... vers Notifications.
 * - keycloak : realm commun "tunicraft" ; client public "notification-front" (Backend/keycloak).
 */
export const CONFIG = {
  apiUrl: 'http://localhost:8085',
  keycloak: {
    url: 'http://localhost:8089',
    realm: 'tunicraft',
    clientId: 'notification-front',
  },
  /** Fréquence de rafraîchissement du compteur de la cloche (ms). */
  rafraichissementMs: 10000,
};
