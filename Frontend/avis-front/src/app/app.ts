import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { messageErreur } from './core/avis-api.service';
import { ToastService } from './core/toast.service';

/** Bandeau de l'application : navigation selon le rôle, utilisateur connecté. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly toast = inject(ToastService);
  protected readonly menu = signal(false);
  protected readonly role = computed(() =>
    this.auth.estAdmin() ? 'Administrateur' : this.auth.estArtisan() ? 'Artisan' : 'Client');

  protected connexion(): void {
    this.auth.connexion().catch((e) => this.toast.erreur(messageErreur(e)));
  }

  protected copierIdentifiant(id: string): void {
    navigator.clipboard?.writeText(id);
    this.toast.succes('Identifiant copié');
  }
}
