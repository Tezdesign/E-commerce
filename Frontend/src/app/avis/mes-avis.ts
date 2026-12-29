import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { Avis, Page } from './models';
import { ToastService } from '../notifications/core/etat.service';
import { AvisCarte } from './avis-carte';
import { AvisFormulaire } from './avis-formulaire';
import { Pagination } from './pagination';

/** [client] Mes avis, quel que soit leur statut (GET /api/avis/me). */
@Component({
  selector: 'app-mes-avis',
  imports: [RouterLink, AvisCarte, AvisFormulaire, Pagination],
  template: `
    <header class="page-entete">
      <div>
        <h1>Mes avis</h1>
        <p class="sous-titre">Vous pouvez les corriger à tout moment. Un avis en modération attend la décision d'un administrateur.</p>
      </div>
    </header>
    @if (page(); as p) {
      <div class="avis-liste">
        @for (a of p.content; track a.id) {
          @if (enEdition() === a.id) {
            <app-avis-formulaire [produitId]="a.produitId" [avis]="a" (enregistre)="fermer(p.page)" (annule)="enEdition.set(null)" />
          } @else {
            <app-avis-carte [avis]="a" [afficherProduit]="true" [afficherStatut]="true">
              <button type="button" class="btn-lien" (click)="enEdition.set(a.id)">Modifier</button>
              @if (a.statut === 'PUBLIE') {
                <button type="button" class="btn-lien danger" (click)="supprimer(a)">Supprimer</button>
              }
            </app-avis-carte>
          }
        } @empty {
          <div class="vide grand">
            <p><strong>Vous n'avez pas encore donné d'avis.</strong></p>
            <p><a routerLink="/boutique">Choisir un produit</a></p>
          </div>
        }
      </div>
      <app-pagination [page]="p" (aller)="charger($event)" />
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
})
export class MesAvis implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);
  protected readonly page = signal<Page<Avis> | null>(null);
  protected readonly enEdition = signal<number | null>(null);

  ngOnInit(): void {
    this.charger(0);
  }

  protected charger(numero: number): void {
    this.api.mesAvis(numero, 10).subscribe({
      next: (p) => this.page.set(p),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected fermer(numero: number): void {
    this.enEdition.set(null);
    this.charger(numero);
  }

  protected supprimer(a: Avis): void {
    if (!confirm('Supprimer définitivement cet avis ?')) return;
    this.api.supprimer(a.id).subscribe({
      next: () => { this.toast.succes('Avis supprimé'); this.charger(0); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
