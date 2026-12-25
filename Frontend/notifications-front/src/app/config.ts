/**
 * Adresses utilisées par le front.
 * - apiUrl : le microservice Notifications (8085). Quand la Gateway de l'équipe sera prête,
 *   remplacer par l'adresse de la Gateway (ex. http://localhost:8093) : les chemins /api/... restent identiques.
 * - keycloak : même realm que tous les microservices ; client public "notification-front"
 *   (créé par outils-microservices/configurer-keycloak-front.sh).
 */
export const CONFIG = {
  apiUrl: 'http://localhost:8085',
  keycloak: {
    url: 'http://localhost:8080',
    realm: 'JobBoardKeycloack',
    clientId: 'notification-front',
  },
  /** Fréquence de rafraîchissement du compteur de la cloche (ms). */
  rafraichissementMs: 10000,
};
