import { NgTemplateOutlet } from '@angular/common';
import { Component, ElementRef, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import Keycloak from 'keycloak-js';

import { ToastService } from './notifications/core/etat.service';
import { Cloche } from './notifications/shared/cloche';
import { PanierLateral, PanierService } from './panier';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, NgTemplateOutlet, Cloche, PanierLateral],
  templateUrl: './app.html',
  host: { '(document:click)': 'fermerMenus($event.target)', '(document:keydown.escape)': 'fermerMenus()' },
})
export class App {
  protected readonly keycloak = inject(Keycloak);

  protected readonly toast = inject(ToastService);

  protected readonly panier = inject(PanierService);

  protected readonly tiroir = signal(false);

  private readonly racine = inject<ElementRef<HTMLElement>>(ElementRef);

  constructor() {
    if (this.panier.client) this.panier.charger(); // pour le compteur du panier
  }

  // l'identifiant sert de destinataire dans l'écran Simulation
  protected copierIdentifiant() {
    navigator.clipboard?.writeText(this.keycloak.tokenParsed?.sub ?? '');
    this.toast.succes('Identifiant copié');
  }

  // un menu (ou le tiroir) se ferme au clic ailleurs, après un choix, ou avec Échap
  protected fermerMenus(cible?: EventTarget | null) {
    const dansLeTiroir = cible instanceof Element && cible.closest('.bascule, .lateral') && !cible.closest('a');
    if (!dansLeTiroir) this.tiroir.set(false);
    this.racine.nativeElement.querySelectorAll('header details[open]').forEach((menu) => {
      const choix = cible instanceof Element && menu.contains(cible) && !cible.closest('a, button');
      if (!choix) menu.removeAttribute('open');
    });
  }

  protected login() {
    this.keycloak.login({ redirectUri: location.href });
  }

  protected logout() {
    this.keycloak.logout({ redirectUri: location.origin + '/' });
  }
}
