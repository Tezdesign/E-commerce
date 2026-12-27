import { computed, signal } from '@angular/core';

export type Role = 'CLIENT' | 'ARTISAN' | 'ADMIN';

export interface Utilisateur {
  /** Identifiant Keycloak (claim "sub") */
  id: string;
  login: string;
  roles: string[];
}

/** Contenu utile d'un jeton JWT de Keycloak. */
interface Claims {
  sub?: string;
  exp?: number;
  preferred_username?: string;
  realm_access?: { roles?: string[] };
}

/**
 * Utilisateur connecté (chapitre 8 : OAuth2 / OpenID Connect).
 * Deux implémentations : KeycloakAuth (architecture complète) et DemoAuth (mode démo).
 * Les rôles servent seulement à afficher les bons écrans : c'est le backend qui protège les données.
 */
export abstract class AuthService {
  readonly utilisateur = signal<Utilisateur | null>(null);
  readonly estClient = computed(() => this.a('CLIENT'));
  readonly estArtisan = computed(() => this.a('ARTISAN'));
  readonly estAdmin = computed(() => this.a('ADMIN'));

  /** Appelé une fois, avant le démarrage d'Angular. */
  abstract initialiser(): Promise<void>;
  /** Jeton valide, ou null pour un visiteur. */
  abstract jeton(): Promise<string | null>;
  abstract connexion(): Promise<void>;
  abstract deconnexion(): void;

  a(role: Role): boolean {
    return this.utilisateur()?.roles.includes(role) ?? false;
  }

  protected charger(claims: object | undefined): void {
    const c = claims as Claims | undefined;
    this.utilisateur.set(
      c?.sub ? { id: c.sub, login: c.preferred_username ?? '', roles: c.realm_access?.roles ?? [] } : null,
    );
  }
}

/** Lit le contenu d'un jeton (sans vérifier sa signature : c'est le rôle du backend). null si expiré ou illisible. */
export function lireJeton(jeton: string, maintenant = Date.now()): object | null {
  try {
    const base64 = jeton.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const octets = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
    const claims = JSON.parse(new TextDecoder().decode(octets)) as Claims;
    return (claims.exp ?? 0) * 1000 > maintenant ? claims : null;
  } catch {
    return null;
  }
}
