import Keycloak from 'keycloak-js';
export const keycloak = new Keycloak({ url: (window as any).KEYCLOAK_URL || 'http://localhost:8080', realm: 'JobBoardKeycloack', clientId: 'angular-app' });
export const isAdmin = () => keycloak.hasRealmRole('admin') ||
  Object.values(keycloak.resourceAccess ?? {}).some(c => c.roles.includes('admin'));
