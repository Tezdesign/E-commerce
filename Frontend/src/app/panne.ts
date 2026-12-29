// Simulation de panne de la banque : logique reprise du front du service Paiement
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';

import { messageErreur } from './catalogue';

@Component({
  selector: 'app-panne',
  template: `
    <h1>Simulation de panne</h1>
    <p>La banque est simulée. La couper montre comment l'application réagit quand un paiement est impossible.</p>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    <article class="carte commande">
      @if (etat.error()) {
        <p class="erreur" role="alert">Service de paiement injoignable.</p>
      } @else if (etat.hasValue()) {
        <h2>Banque : {{ etat.value().passerelleDisponible ? 'en service' : 'en panne' }}</h2>
        @if (etat.value().passerelleDisponible) {
          <button type="button" class="principal" [disabled]="envoi()" (click)="basculer('panne')">Mettre en panne</button>
        } @else {
          <button type="button" class="principal" [disabled]="envoi()" (click)="basculer('retablir')">Rétablir</button>
        }
      } @else {
        <p class="chargement">Chargement…</p>
      }
      <button type="button" (click)="etat.reload()">Actualiser</button>
    </article>
    <p class="alerte">
      Pendant la panne, Eureka retire le service de paiement : les paiements et les factures deviennent indisponibles et les
      nouvelles commandes restent en attente. Après le rétablissement, comptez une à deux minutes avant le retour à la normale.
    </p>
  `,
})
export class Panne {
  private readonly http = inject(HttpClient);
  protected readonly erreur = signal('');
  protected readonly envoi = signal(false);
  protected readonly etat = httpResource<{ passerelleDisponible: boolean }>(() => '/simulation/passerelle');

  protected basculer(action: 'panne' | 'retablir') {
    this.erreur.set('');
    this.envoi.set(true);
    this.http.post(`/simulation/passerelle/${action}`, {}).subscribe({
      next: () => {
        this.envoi.set(false);
        this.etat.reload();
      },
      error: (e) => {
        this.envoi.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
