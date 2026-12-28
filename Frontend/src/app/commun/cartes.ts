import { DecimalPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Produit tel que le renvoie le service commun (sans stock ni description). */
export interface ProduitResume {
  produitId: number;
  nom: string;
  prix: number;
  images: string[] | null;
  categorieNom: string;
  noteMoyenne: number | null;
}

@Component({
  selector: 'app-cartes-resume',
  imports: [DecimalPipe, RouterLink],
  template: `
    <div class="grille">
      @for (p of produits(); track p.produitId) {
        <article class="carte">
          @if (p.images?.[0]) {
            <img [src]="p.images![0]" [alt]="p.nom" />
          } @else {
            <div class="vignette" aria-hidden="true">{{ p.nom[0] }}</div>
          }
          <small>{{ p.categorieNom }}</small>
          <h2><a [routerLink]="['/boutique', p.produitId]">{{ p.nom }}</a></h2>
          <strong>{{ p.prix | number: '1.3-3' }} DT</strong>
          @if (p.noteMoyenne !== null) { <small>★ {{ p.noteMoyenne | number: '1.1-1' }} / 5</small> }
        </article>
      }
    </div>
  `,
})
export class CartesResume {
  readonly produits = input.required<ProduitResume[]>();
}
