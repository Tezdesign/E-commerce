import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import Keycloak from 'keycloak-js';

import { ToastService } from './notifications/core/etat.service';
import { Cloche } from './notifications/shared/cloche';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Cloche],
  templateUrl: './app.html'
})
export class App {
  protected readonly keycloak = inject(Keycloak);

  protected readonly toast = inject(ToastService);

  // l'identifiant sert de destinataire dans l'écran Simulation
  protected copierIdentifiant() {
    navigator.clipboard?.writeText(this.keycloak.tokenParsed?.sub ?? '');
    this.toast.succes('Identifiant copié');
  }

  protected login() {
    this.keycloak.login({ redirectUri: location.href });
  }

  protected logout() {
    this.keycloak.logout({ redirectUri: location.origin + '/' });
  }
}
