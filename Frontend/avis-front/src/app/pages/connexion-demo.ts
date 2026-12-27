import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { messageErreur } from '../core/avis-api.service';
import { CompteDemo, DemoAuth } from '../core/demo-auth.service';
import { ToastService } from '../core/toast.service';

const DESCRIPTIONS: Record<string, string> = {
  client: 'A reçu les produits 1, 2 et 5',
  amira: 'A reçu les produits 1 et 3',
  artisan: 'Voit les avis sur ses produits',
  admin: 'Modère les avis et simule les autres services',
};

/** Mode démo seulement : choisir un compte (remplace la page de connexion de Keycloak). */
@Component({
  selector: 'app-connexion-demo',
  template: `
    <header class="page-entete">
      <div>
        <h1>Choisir un compte de démonstration</h1>
        <p class="sous-titre">Mode démo, sans mot de passe. Avec Docker, c'est Keycloak qui gère la connexion.</p>
      </div>
    </header>
    <div class="comptes">
      @for (c of comptes(); track c.login) {
        <button type="button" class="carte compte" (click)="choisir(c)">
          <strong>{{ c.login }}</strong><span>{{ c.role }}</span><small>{{ descriptions[c.login] }}</small>
        </button>
      }
    </div>
  `,
})
export class ConnexionDemo implements OnInit {
  private readonly auth = inject(AuthService) as DemoAuth;
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  protected readonly comptes = signal<CompteDemo[]>([]);
  protected readonly descriptions = DESCRIPTIONS;

  ngOnInit(): void {
    this.auth.comptes().then((c) => this.comptes.set(c))
      .catch(() => this.toast.erreur('avis-service ne répond pas : lancez-le avec le profil demo'));
  }

  protected choisir(c: CompteDemo): void {
    const accueil: Record<string, string> = { ARTISAN: '/artisan', ADMIN: '/admin/moderation' };
    this.auth.choisir(c.login)
      .then(() => this.router.navigateByUrl(accueil[c.role] ?? '/produits'))
      .catch((e) => this.toast.erreur(messageErreur(e)));
  }
}
