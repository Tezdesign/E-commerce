/** Mode démo : le front appelle directement avis-service (profil "demo"), sans Gateway ni Keycloak. */
export const CONFIG = {
  demo: true,
  apiUrl: 'http://localhost:8088',
  simulationUrl: 'http://localhost:8088/api/simulation',
  keycloak: { url: '', realm: '', clientId: '' },
};
