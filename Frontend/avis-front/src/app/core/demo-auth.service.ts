import { CONFIG } from '../config';
import { AuthService, lireJeton } from './auth.service';

export interface CompteDemo {
  login: string;
  id: string;
  prenom: string;
  nom: string;
  role: string;
}

const CLE = 'avis-demo-jeton';

/** Mode démo : avis-service (profil "demo") délivre un jeton pour le compte choisi, sans mot de passe. */
export class DemoAuth extends AuthService {
  private valeur: string | null = null;

  async initialiser(): Promise<void> {
    this.utiliser(sessionStorage.getItem(CLE));
  }

  async jeton(): Promise<string | null> {
    return this.valeur;
  }

  async connexion(): Promise<void> {
    location.assign('/connexion');
  }

  async comptes(): Promise<CompteDemo[]> {
    return this.appeler<CompteDemo[]>('/comptes');
  }

  async choisir(login: string): Promise<void> {
    this.utiliser((await this.appeler<{ jeton: string }>(`/jeton/${login}`, 'POST')).jeton);
  }

  deconnexion(): void {
    this.utiliser(null);
    location.assign('/');
  }

  /** Jeton refusé (le service a redémarré, sa clé a changé) : on redevient visiteur. */
  oublier(): void {
    this.utiliser(null);
  }

  private utiliser(jeton: string | null): void {
    const claims = jeton ? lireJeton(jeton) : null;
    this.valeur = claims ? jeton : null;
    if (this.valeur) sessionStorage.setItem(CLE, this.valeur);
    else sessionStorage.removeItem(CLE);
    this.charger(claims ?? undefined);
  }

  private async appeler<T>(chemin: string, method = 'GET'): Promise<T> {
    const reponse = await fetch(`${CONFIG.apiUrl}/api/demo${chemin}`, { method });
    if (!reponse.ok) throw new Error(`Erreur ${reponse.status}`);
    return reponse.json() as Promise<T>;
  }
}
