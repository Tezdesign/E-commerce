import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AvisApi, messageErreur } from '../core/avis-api.service';
import { NoteProduit, Page } from '../core/models';
import { Etoiles } from '../shared/etoiles';
import { nombreAvisTexte, noteTexte } from '../shared/format';
import { Pagination } from '../shared/pagination';

/** Accueil public : les produits et leur note (GET /api/produits/notes). */
@Component({
  selector: 'app-produits',
  imports: [RouterLink, Etoiles, Pagination],
  template: `
    <header class="page-entete">
      <div>
        <h1>Ce que les clients pensent de nos artisans</h1>
        <p class="sous-titre">Chaque avis vient d'un client qui a reçu le produit.</p>
      </div>
    </header>
    @if (erreur(); as e) {
      <div class="vide grand">
        <p>{{ e }}</p>
        <button type="button" class="btn secondaire" (click)="charger(0)">Réessayer</button>
      </div>
    } @else if (page(); as p) {
      <div class="grille-produits">
        @for (produit of p.content; track produit.produitId) {
          <a class="carte produit" [routerLink]="['/produits', produit.produitId]">
            <div class="motif" [attr.data-teinte]="produit.produitId % 3" aria-hidden="true"></div>
            <div class="produit-corps">
              <strong>{{ produit.nom ?? 'Produit n°' + produit.produitId }}</strong>
              <span class="note-ligne">
                <app-etoiles [note]="produit.moyenne" />
                @if (produit.moyenne !== null) { <b>{{ note(produit.moyenne) }}</b> }
                {{ nombre(produit.nombreAvis) }}
              </span>
            </div>
          </a>
        } @empty {
          <div class="vide grand">Aucun produit pour le moment. Ils arrivent du Catalogue par RabbitMQ.</div>
        }
      </div>
      <app-pagination [page]="p" (aller)="charger($event)" />
    } @else {
      <p class="vide">Chargement…</p>
    }
  `,
})
export class Produits implements OnInit {
  private readonly api = inject(AvisApi);
  protected readonly page = signal<Page<NoteProduit> | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly note = noteTexte;
  protected readonly nombre = nombreAvisTexte;

  ngOnInit(): void {
    this.charger(0);
  }

  protected charger(numero: number): void {
    this.api.produits(numero, 12).subscribe({
      next: (p) => { this.erreur.set(null); this.page.set(p); },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
