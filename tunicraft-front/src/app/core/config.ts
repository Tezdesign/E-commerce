/**
 * Le backend n'est PAS modifie pour l'interface : aucun CORS ni nouveau client Keycloak.
 * Les appels partent vers la meme origine (http://localhost:4200) et le serveur de
 * developpement Angular les relaie (proxy.conf.json) :
 *   /realms/**          -> Keycloak       http://localhost:8080
 *   /paiements/**       -> API Gateway    http://localhost:8085
 *   /factures/**        -> API Gateway    http://localhost:8085
 *   /gateway-health     -> API Gateway    http://localhost:8085/actuator/health
 *   /simulation/**      -> Paiement       http://localhost:8084 (direct : on peut retablir meme si DOWN dans Eureka)
 *   /paiement-health    -> Paiement       http://localhost:8084/actuator/health
 */
export const CONFIG = {
  tokenUrl: '/realms/tunicraft/protocol/openid-connect/token',
  /**
   * Client Keycloak existant du realm tunicraft (le meme que la requete Postman 0a).
   * Secret de DEVELOPPEMENT uniquement : en production, on utiliserait un client public avec PKCE.
   */
  clientId: 'paiement-service',
  clientSecret: 'paiement-secret-dev',
  /** Client Keycloak dont on lit les roles (CLIENT / ADMIN), comme le fait Paiement */
  clientRoles: 'paiement-service',
} as const;
