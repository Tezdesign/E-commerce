// « Mes commandes » : repris du front du service Commandes
import { DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';

import { messageErreur } from './catalogue';
import { Ligne, PanierService } from './panier';

interface Commande {
  id: number;
  statut: 'EN_ATTENTE_PAIEMENT' | 'PAYEE' | 'LIVREE' | 'ANNULEE';
  montantTotal: number;
  adresseLivraison: string;
  lignes: Ligne[];
}

@Component({
  selector: 'app-mes-commandes',
  imports: [DecimalPipe],
  template: `
    <h1>Mes commandes</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    @if (commandes.error()) {
      <p class="erreur" role="alert">Service des commandes indisponible.</p>
    } @else if (commandes.hasValue()) {
      @for (c of commandes.value().content; track c.id) {
        <article class="carte commande">
          <h2>Commande n° {{ c.id }}</h2>
          <strong>{{ c.montantTotal | number: '1.3-3' }} DT</strong>
          <p>
            @for (l of c.lignes; track $index) { <span>{{ l.quantite }} × {{ l.nomProduit }} </span> }
            — {{ c.adresseLivraison }}
          </p>
          @if (c.statut === 'ANNULEE') {
            <span class="badge rupture">Commande annulée</span>
          } @else {
            <ol class="etapes">
              @for (e of etapes; track e) { <li [class.fait]="$index <= rang(c.statut)">{{ e }}</li> }
            </ol>
            @if (c.statut !== 'LIVREE') { <button type="button" (click)="annuler(c.id)">Annuler</button> }
          }
        </article>
      } @empty {
        <p>Vous n’avez pas encore de commande.</p>
      }
    } @else {
      <p>Chargement…</p>
    }
  `,
})
export class MesCommandes {
  private readonly http = inject(HttpClient);
  private readonly panier = inject(PanierService);
  protected readonly etapes = ['Commandée', 'Payée', 'Livrée'];
  protected readonly erreur = signal('');
  protected readonly commandes = httpResource<{ content: Commande[] }>(() => {
    this.panier.passees();
    return { url: '/commandes', params: { size: 50, sort: 'id,desc' } };
  });

  protected rang(statut: Commande['statut']) {
    return statut === 'LIVREE' ? 2 : statut === 'PAYEE' ? 1 : 0;
  }

  protected annuler(id: number) {
    this.erreur.set('');
    this.http.post(`/commandes/${id}/annulation`, {}).subscribe({
      next: () => this.commandes.reload(),
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
