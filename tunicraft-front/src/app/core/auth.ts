import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { CONFIG } from './config';

interface ReponseJeton {
  access_token: string;
  refresh_token: string;
  expires_in: number;
}

interface Session {
  jeton: string;
  refresh: string;
  /** Expiration du jeton d'acces (ms depuis 1970) */
  expire: number;
}

const CLE_STOCKAGE = 'tunicraft-session';

/** Lit la partie centrale d'un JWT (base64url) sans verifier la signature : c'est le role du serveur */
function lireJwt(jeton: string): Record<string, any> {
  try {
    const base64 = jeton.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
        .join(''),
    );
    return JSON.parse(json);
  } catch {
    return {};
  }
}

/**
 * Connexion aupres de Keycloak (realm tunicraft) avec le meme client que Postman (paiement-service).
 * Le jeton est garde dans sessionStorage (efface a la fermeture de l'onglet)
 * et renouvele automatiquement avec le refresh_token avant son expiration.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);
  private session = signal<Session | null>(this.lireSession());
  private renouvellement?: Promise<void>;

  readonly connecte = computed(() => this.session() !== null);
  private claims = computed(() => {
    const s = this.session();
    return s ? lireJwt(s.jeton) : {};
  });

  /** Nom Keycloak, ex. "cli-010" ou "ahmed" */
  get username(): string {
    return this.claims()['preferred_username'] ?? '';
  }

  get nomComplet(): string {
    const c = this.claims();
    return [c['given_name'], c['family_name']].filter(Boolean).join(' ') || this.username;
  }

  /** Identifiant client utilise par Paiement : "cli-010" -> "CLI-010" */
  get clientId(): string {
    return this.username.toUpperCase();
  }

  get estAdmin(): boolean {
    const roles: string[] = this.claims()['resource_access']?.[CONFIG.clientRoles]?.roles ?? [];
    return roles.includes('ADMIN');
  }

  get role(): string {
    return this.estAdmin ? 'ADMIN' : 'CLIENT';
  }

  /** grant_type=password : meme appel que la requete Postman 0a */
  async connecter(username: string, password: string): Promise<void> {
    const corps = new HttpParams()
      .set('grant_type', 'password')
      .set('client_id', CONFIG.clientId)
      .set('client_secret', CONFIG.clientSecret)
      .set('username', username)
      .set('password', password);
    const r = await firstValueFrom(this.http.post<ReponseJeton>(CONFIG.tokenUrl, corps));
    this.enregistrer(r);
  }

  /** Renvoie un jeton valide, en le renouvelant s'il expire dans moins de 30 s */
  async jeton(): Promise<string | undefined> {
    const s = this.session();
    if (!s) return undefined;
    if (s.expire - Date.now() > 30_000) return s.jeton;
    this.renouvellement ??= this.renouveler().finally(() => (this.renouvellement = undefined));
    await this.renouvellement;
    return this.session()?.jeton;
  }

  deconnecter(): void {
    this.session.set(null);
    sessionStorage.removeItem(CLE_STOCKAGE);
    this.router.navigateByUrl('/login');
  }

  private async renouveler(): Promise<void> {
    const s = this.session();
    if (!s) return;
    const corps = new HttpParams()
      .set('grant_type', 'refresh_token')
      .set('client_id', CONFIG.clientId)
      .set('client_secret', CONFIG.clientSecret)
      .set('refresh_token', s.refresh);
    try {
      this.enregistrer(await firstValueFrom(this.http.post<ReponseJeton>(CONFIG.tokenUrl, corps)));
    } catch {
      // Session Keycloak expiree : retour a la page de connexion
      this.deconnecter();
    }
  }

  private enregistrer(r: ReponseJeton): void {
    const s: Session = { jeton: r.access_token, refresh: r.refresh_token, expire: Date.now() + r.expires_in * 1000 };
    this.session.set(s);
    sessionStorage.setItem(CLE_STOCKAGE, JSON.stringify(s));
  }

  private lireSession(): Session | null {
    try {
      const brut = sessionStorage.getItem(CLE_STOCKAGE);
      return brut ? (JSON.parse(brut) as Session) : null;
    } catch {
      return null;
    }
  }
}
