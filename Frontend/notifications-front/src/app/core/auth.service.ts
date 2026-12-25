import { Injectable, InjectionToken, inject } from '@angular/core';
import Keycloak from 'keycloak-js';

/** Instance Keycloak créée dans main.ts avant le démarrage d'Angular. */
export const KEYCLOAK = new InjectionToken<Keycloak>('KEYCLOAK');

/**
 * Accès à l'utilisateur connecté (chapitre 8 : Keycloak, OAuth2 / OpenID Connect).
 * Le jeton JWT est envoyé au microservice par authInterceptor.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = inject(KEYCLOAK);

  /** Identifiant Keycloak (claim "sub") : c'est le destinataireId des notifications. */
  get sub(): string {
    return this.keycloak.tokenParsed?.sub ?? '';
  }

  get username(): string {
    return (this.keycloak.tokenParsed?.['preferred_username'] as string) ?? '';
  }

  /** Rôles du realm et des clients, comme le lit SecurityConfig côté backend. */
  get roles(): string[] {
    const t = this.keycloak.tokenParsed;
    const roles = [...(t?.realm_access?.roles ?? [])];
    for (const client of Object.values(t?.resource_access ?? {})) {
      roles.push(...(client.roles ?? []));
    }
    return roles;
  }

  get isAdmin(): boolean {
    return this.roles.some((r) => r.toLowerCase() === 'admin');
  }

  /** Renvoie un jeton valide (renouvelé s'il expire dans moins de 30 s). */
  async token(): Promise<string> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.keycloak.login();
    }
    return this.keycloak.token ?? '';
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: window.location.origin });
  }

  compte(): void {
    this.keycloak.accountManagement();
  }
}
