import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import Keycloak from 'keycloak-js';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { Avis, NoteArtisan, NoteProduit, Page } from './models';
import { ToastService } from '../notifications/core/etat.service';
import { AvisCarte } from './avis-carte';
import { Etoiles } from './etoiles';
import { nombreAvisTexte, noteTexte } from './format';
import { Pagination } from './pagination';
import { Signaler } from './signaler';

/** [artisan] Cas d'utilisation A6 : consulter les avis sur ses produits. */
@Component({
  selector: 'app-artisan',
  imports: [RouterLink, AvisCarte, Etoiles, Pagination, Signaler],
  template: `
    <header class="page-entete">
      <div>
        <h1>Ma réputation</h1>
        <p class="sous-titre">Les avis laissés par les clients sur vos produits.</p>
      </div>
    </header>
    <div class="fiche">
      <aside class="carte resume">
        @if (reputation(); as r) {
          <div class="moyenne">
            <span class="chiffre">{{ note(r.moyenne) }}</span>
            <div><app-etoiles [note]="r.moyenne" /><small>{{ nombre(r.nombreAvis) }}</small></div>
          </div>
        }
        <div>
          <h2>Mes produits</h2>
          @for (p of produits(); track p.produitId) {
            <p class="note-ligne">
              <b>{{ note(p.moyenne) }}</b>
              <span><a [routerLink]="['/boutique', p.produitId]">{{ p.nom }}</a> · {{ nombre(p.nombreAvis) }}</span>
            </p>
          } @empty { <p class="vide">Aucun produit.</p> }
        </div>
      </aside>
      <section>
        <div class="barre-outils"><h2>Derniers avis reçus</h2></div>
        @if (avis(); as p) {
          <div class="avis-liste">
            @for (a of p.content; track a.id) {
              <app-avis-carte [avis]="a" [afficherProduit]="true">
                <button type="button" class="btn-lien" (click)="signale.set(a.id)">Signaler</button>
                @if (signale() === a.id) {
                  <app-signaler [avisId]="a.id" (ferme)="apresSignalement($event)" />
                }
              </app-avis-carte>
            } @empty { <div class="vide grand">Aucun avis reçu pour le moment.</div> }
          </div>
          <app-pagination [page]="p" (aller)="chargerAvis($event)" />
        }
      </section>
    </div>
  `,
})
export class Artisan implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);
  private readonly id = inject(Keycloak).tokenParsed?.sub ?? '';
  protected readonly reputation = signal<NoteArtisan | null>(null);
  protected readonly produits = signal<NoteProduit[]>([]);
  protected readonly avis = signal<Page<Avis> | null>(null);
  protected readonly signale = signal<number | null>(null);
  protected readonly note = noteTexte;
  protected readonly nombre = nombreAvisTexte;

  ngOnInit(): void {
    this.toutCharger();
  }

  private toutCharger(): void {
    const error = (e: HttpErrorResponse) => this.toast.erreur(messageErreur(e));
    this.api.noteArtisan(this.id).subscribe({ next: (r) => this.reputation.set(r), error });
    this.api.produits(0, 50, this.id).subscribe({ next: (p) => this.produits.set(p.content), error });
    this.chargerAvis(0);
  }

  protected chargerAvis(page: number): void {
    this.api.lister({ artisanId: this.id, page, size: 10 }).subscribe({
      next: (p) => this.avis.set(p),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected apresSignalement(envoye: boolean): void {
    this.signale.set(null);
    if (envoye) this.toutCharger();
  }
}
