import { DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import Keycloak from 'keycloak-js';

import { API, Categorie, PageProduits, Produit, messageErreur } from './catalogue';
import { PanierService } from './panier';

@Component({
  selector: 'app-boutique',
  imports: [DecimalPipe, RouterLink],
  template: `
    <h1>Boutique</h1>
    <div class="filtres">
      <button type="button" [class.actif]="categorieId() === null" (click)="filtrer(null)">Tout</button>
      @if (categories.hasValue()) {
        @for (c of categories.value(); track c.id) {
          <button type="button" [class.actif]="categorieId() === c.id" (click)="filtrer(c.id)">{{ c.nom }}</button>
        }
      }
    </div>

    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    <p class="succes" role="status">{{ succes() }}</p>

    @if (produits.error()) {
      <p class="erreur" role="alert">Catalogue indisponible. Vérifiez la gateway et le service.</p>
    } @else if (produits.hasValue()) {
      <div class="grille">
        @for (p of produits.value().content; track p.id) {
          <article class="carte">
            @if (p.images[0]) {
              <img [src]="p.images[0]" [alt]="p.nom" />
            } @else {
              <div class="vignette" aria-hidden="true">{{ p.nom[0] }}</div>
            }
            <small>{{ p.categorieNom }}</small>
            <h2><a [routerLink]="['/boutique', p.id]">{{ p.nom }}</a></h2>
            <p>{{ p.description }}</p>
            <strong>{{ p.prix | number: '1.3-3' }} DT</strong>
            @if (p.quantiteDisponible === 0) {
              <span class="badge rupture">Rupture de stock</span>
            } @else {
              <span class="badge">{{ p.quantiteDisponible }} en stock</span>
            }
            @if (panier.peutAjouter && p.quantiteDisponible > 0) {
              <button type="button" class="principal" (click)="panier.ajouter(p.id)">Ajouter au panier</button>
            }
            @if (admin) { <button type="button" (click)="retirer(p)">Retirer</button> }
          </article>
        } @empty {
          <p>Aucun produit dans cette catégorie.</p>
        }
      </div>

      @if (produits.value().page.totalPages > 1) {
        <nav class="pages" aria-label="Pagination">
          <button type="button" [disabled]="page() === 0" (click)="page.set(page() - 1)">Précédent</button>
          <span>Page {{ page() + 1 }} / {{ produits.value().page.totalPages }}</span>
          <button type="button" [disabled]="page() + 1 >= produits.value().page.totalPages"
                  (click)="page.set(page() + 1)">Suivant</button>
        </nav>
      }
    } @else {
      <p>Chargement…</p>
    }
  `,
})
export class Boutique {
  private readonly http = inject(HttpClient);
  protected readonly panier = inject(PanierService);
  protected readonly admin = !!inject(Keycloak).hasRealmRole('ADMIN');
  protected readonly categorieId = signal<number | null>(null);
  protected readonly page = signal(0);
  protected readonly erreur = signal('');
  protected readonly succes = signal('');
  protected readonly categories = httpResource<Categorie[]>(() => `${API}/categories`);
  protected readonly produits = httpResource<PageProduits>(() => {
    const id = this.categorieId();
    return `${API}/produits?size=12&page=${this.page()}` + (id === null ? '' : `&categorieId=${id}`);
  });

  protected filtrer(id: number | null) {
    this.categorieId.set(id);
    this.page.set(0);
  }

  protected retirer(p: Produit) {
    if (!confirm(`Retirer « ${p.nom} » de la boutique ?`)) return;
    this.erreur.set('');
    this.succes.set('');
    this.http.delete(`${API}/produits/${p.id}`).subscribe({
      next: () => {
        this.succes.set('Produit retiré de la vente.');
        this.produits.reload();
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
