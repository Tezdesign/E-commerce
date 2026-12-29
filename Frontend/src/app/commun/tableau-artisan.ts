// Tableau de bord de l'artisan : ses ventes, vues par le service commun
import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, signal } from '@angular/core';

import { messageErreur } from '../catalogue';

interface Tableau {
  du: string;
  au: string;
  chiffreAffaires: number;
  montantEncaisse: number;
  nombreVentes: number;
  meilleursProduits: { produitId: number; nom: string; quantite: number; montant: number }[];
  delaiMoyenLivraisonHeures: number | null;
  noteMoyenne: number | null;
}

@Component({
  selector: 'app-tableau-artisan',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h1>Mes ventes</h1>
    <div class="filtres">
      <label>Du <input #du type="date" [value]="periode().du" /></label>
      <label>Au <input #au type="date" [value]="periode().au" /></label>
      <button type="button" (click)="periode.set({ du: du.value, au: au.value })">Afficher</button>
    </div>
    @if (tableau.error()) {
      <p class="erreur" role="alert">{{ erreur() }}</p>
    } @else if (tableau.hasValue()) {
      @let t = tableau.value();
      <p>Du {{ t.du | date: 'dd/MM/yyyy' }} au {{ t.au | date: 'dd/MM/yyyy' }}</p>
      <div class="grille">
        <article class="carte"><span>Chiffre d'affaires</span><strong class="chiffre">{{ t.chiffreAffaires | number: '1.3-3' }} DT</strong></article>
        <article class="carte"><span>Montant encaissé</span><strong class="chiffre">{{ t.montantEncaisse | number: '1.3-3' }} DT</strong></article>
        <article class="carte"><span>Commandes</span><strong class="chiffre">{{ t.nombreVentes }}</strong></article>
        <article class="carte"><span>Délai moyen de livraison</span><strong class="chiffre">{{ t.delaiMoyenLivraisonHeures === null ? '—' : (t.delaiMoyenLivraisonHeures | number: '1.0-1') + ' h' }}</strong></article>
        <article class="carte"><span>Note moyenne</span><strong class="chiffre">{{ t.noteMoyenne === null ? '—' : (t.noteMoyenne | number: '1.1-1') + ' / 5' }}</strong></article>
      </div>
      <h2>Meilleurs produits</h2>
      <table>
        <thead><tr><th>Produit</th><th>Quantité</th><th>Montant</th></tr></thead>
        <tbody>
          @for (p of t.meilleursProduits; track p.produitId) {
            <tr><td>{{ p.nom }}</td><td>{{ p.quantite }}</td><td>{{ p.montant | number: '1.3-3' }} DT</td></tr>
          } @empty {
            <tr><td colspan="3">Aucune vente sur cette période.</td></tr>
          }
        </tbody>
      </table>
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
})
export class TableauArtisan {
  protected readonly periode = signal({ du: '', au: '' }); // vide : les 30 derniers jours
  protected readonly tableau = httpResource<Tableau>(() => {
    const { du, au } = this.periode();
    return { url: '/commun/tableau-de-bord/artisan', params: { ...(du && { du }), ...(au && { au }) } as Record<string, string> };
  });

  protected erreur() {
    const e = this.tableau.error() as { status?: number; error?: { detail?: string } };
    return e?.status === 400 ? messageErreur(e as { status: number }) : 'Service intelligence indisponible.';
  }
}
