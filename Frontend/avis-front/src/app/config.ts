/**
 * Adresses utilisées par le front (architecture complète).
 * - apiUrl : la Gateway de l'équipe (8085), seul point d'entrée.
 * - simulationUrl : /avis/... est la route préfixée d'Avis (/api/simulation est celle de Notifications).
 * - keycloak : realm commun "tunicraft", client public "avis-front" (Backend/keycloak).
 *
 * "npm run demo" remplace ce fichier par config.demo.ts.
 */
export const CONFIG = {
  demo: false,
  apiUrl: 'http://localhost:8085',
  simulationUrl: 'http://localhost:8085/avis/api/simulation',
  keycloak: {
    url: 'http://localhost:8089',
    realm: 'tunicraft',
    clientId: 'avis-front',
  },
};
