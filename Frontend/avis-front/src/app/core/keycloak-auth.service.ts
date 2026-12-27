import Keycloak from 'keycloak-js';
import { CONFIG } from '../config';
import { AuthService } from './auth.service';

/** Connexion par la page de Keycloak : flux Authorization Code + PKCE. */
export class KeycloakAuth extends AuthService {
  private readonly keycloak = new Keycloak(CONFIG.keycloak);
  private disponible = false;

  async initialiser(): Promise<void> {
    try {
      // check-sso : retrouve la session si elle existe, sans obliger un visiteur à se connecter
      await this.keycloak.init({
        onLoad: 'check-sso',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        pkceMethod: 'S256',
        checkLoginIframe: false,
      });
      this.disponible = true;
      this.charger(this.keycloak.tokenParsed);
    } catch (err) {
      console.error('Keycloak injoignable sur ' + CONFIG.keycloak.url, err);
    }
  }

  async jeton(): Promise<string | null> {
    if (!this.keycloak.authenticated) return null;
    try {
      await this.keycloak.updateToken(30); // renouvelé s'il expire dans moins de 30 s
    } catch {
      this.utilisateur.set(null); // session terminée : on redevient visiteur
      return null;
    }
    return this.keycloak.token ?? null;
  }

  async connexion(): Promise<void> {
    if (!this.disponible) {
      throw new Error(`Keycloak est injoignable (${CONFIG.keycloak.url}). Démarrez-le, puis rechargez la page.`);
    }
    await this.keycloak.login({ redirectUri: location.href });
  }

  deconnexion(): void {
    void this.keycloak.logout({ redirectUri: location.origin });
  }
}
