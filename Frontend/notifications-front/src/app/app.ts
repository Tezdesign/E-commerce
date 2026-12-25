import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { EtatService, ToastService } from './core/etat.service';
import { Cloche } from './shared/cloche';

/** Bandeau de l'application : navigation, cloche, utilisateur connecté. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Cloche],
  templateUrl: './app.html',
})
export class App {
  protected readonly auth = inject(AuthService);
  protected readonly etat = inject(EtatService);
  protected readonly toast = inject(ToastService);
  protected readonly menuUtilisateur = signal(false);

  protected copierIdentifiant(): void {
    navigator.clipboard?.writeText(this.auth.sub);
    this.toast.succes('Identifiant copié');
  }
}
