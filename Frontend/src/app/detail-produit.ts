import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AvisProduit } from './avis/avis-produit';
import { API, Produit } from './catalogue';
import { ProduitsSimilaires } from './commun/similaires';
import { PanierService } from './panier';

@Component({
  selector: 'app-detail-produit',
  imports: [AvisProduit, DatePipe, DecimalPipe, ProduitsSimilaires, RouterLink],
  template: `
    <p><a routerLink="/boutique">← Retour à la boutique</a></p>

    @if (produit.error()) {
      <p class="erreur" role="alert">
        {{ produit.statusCode() === 404 ? 'Produit introuvable ou retiré de la vente.' : 'Catalogue indisponible.' }}
      </p>
    } @else if (produit.hasValue()) {
      @let p = produit.value();
      <article class="carte">
        @for (image of p.images; track $index) {
          <img [src]="image" [alt]="p.nom" />
        } @empty {
          <div class="vignette" aria-hidden="true">{{ p.nom[0] }}</div>
        }
        <small>{{ p.categorieNom }}</small>
        <h1>{{ p.nom }}</h1>
        <p>{{ p.description || 'Aucune description.' }}</p>
        <strong>{{ p.prix | number: '1.3-3' }} DT</strong>
        @if (p.quantiteDisponible === 0) {
          <span class="badge rupture">Rupture de stock</span>
        } @else {
          <span class="badge">{{ p.quantiteDisponible }} en stock</span>
        }
        @if (panier.peutAjouter && p.quantiteDisponible > 0) {
          <button type="button" class="principal" (click)="panier.ajouter(p.id)">Ajouter au panier</button>
        }
        <small>Ajouté le {{ p.dateCreation | date: 'dd/MM/yyyy' }}</small>
      </article>
      <app-avis-produit [produitId]="id()" />
      <app-produits-similaires [produitId]="id()" />
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
})
export class DetailProduit {
  readonly id = input.required<string>();
  protected readonly panier = inject(PanierService);
  protected readonly produit = httpResource<Produit>(() => `${API}/produits/${encodeURIComponent(this.id())}`);
}
