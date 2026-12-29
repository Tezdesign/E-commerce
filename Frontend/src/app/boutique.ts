import { DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import Keycloak from 'keycloak-js';

import { API, Categorie, PageProduits, Produit, messageErreur } from './catalogue';
import { CartesResume, ProduitResume } from './commun/cartes';
import { PanierService } from './panier';

@Component({
  selector: 'app-boutique',
  imports: [CartesResume, DecimalPipe, RouterLink],
  template: `
    <h1>Boutique</h1>
    <div class="filtres">
      <input #saisie type="search" placeholder="Chercher un produit" aria-label="Chercher un produit"
             (input)="saisir(saisie.value)" />
    </div>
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

    @if (q()) {
      @if (recherche.error()) {
        <p class="erreur" role="alert">Recherche indisponible. Effacez le champ pour voir toute la boutique.</p>
      } @else if (recherche.hasValue()) {
        @let r = recherche.value();
        <p>{{ r.page.totalElements }} résultat(s) pour « {{ q() }} »</p>
        <app-cartes-resume [produits]="r.content" />
        @if (!r.content.length) { <p class="vide">Aucun produit ne correspond. Essayez un autre mot ou effacez le champ.</p> }
        @if (r.page.totalPages > 1) {
          <nav class="pages" aria-label="Pagination">
            <button type="button" [disabled]="page() === 0" (click)="page.set(page() - 1)">Précédent</button>
            <span>Page {{ page() + 1 }} / {{ r.page.totalPages }}</span>
            <button type="button" [disabled]="page() + 1 >= r.page.totalPages" (click)="page.set(page() + 1)">Suivant</button>
          </nav>
        }
      } @else {
        <p class="chargement">Recherche…</p>
      }
    } @else if (produits.error()) {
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
          <p class="vide">Aucun produit dans cette catégorie.</p>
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
      <p class="chargement">Chargement…</p>
    }

    @if (!q() && pourVous.hasValue() && pourVous.value().length) {
      <section class="suggestions">
        <h2>Pour vous</h2>
        <app-cartes-resume [produits]="pourVous.value()" />
      </section>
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

  protected readonly q = signal('');
  protected readonly recherche = httpResource<{ content: ProduitResume[]; page: { totalPages: number; totalElements: number } }>(() => {
    const q = this.q();
    if (!q) return undefined;
    const id = this.categorieId();
    return { url: '/commun/recherche/produits', params: { q, page: this.page(), size: 12, ...(id !== null && { categorieId: id }) } };
  });
  // client seulement ; service commun en panne : la section reste cachée
  private readonly client = !!inject(Keycloak).hasRealmRole('CLIENT');
  protected readonly pourVous = httpResource<ProduitResume[]>(() => (this.client ? '/commun/recommandations/moi' : undefined));

  private attente?: ReturnType<typeof setTimeout>;

  // recherche pendant la frappe : une seule requête, 300 ms après la dernière touche
  protected saisir(texte: string) {
    clearTimeout(this.attente);
    this.attente = setTimeout(() => {
      this.q.set(texte.trim());
      this.page.set(0);
    }, 300);
  }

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
