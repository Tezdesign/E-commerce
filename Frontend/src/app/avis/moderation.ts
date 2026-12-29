import { Component, OnInit, inject, signal } from '@angular/core';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { Avis, MOTIFS, Page, STATUTS, Signalement, StatutAvis } from './models';
import { ToastService } from '../notifications/core/etat.service';
import { AvisCarte } from './avis-carte';
import { dateRelative } from './format';
import { Pagination } from './pagination';

/** [admin] Décider des avis signalés : republier, masquer ou supprimer. */
@Component({
  selector: 'app-admin-moderation',
  imports: [AvisCarte, Pagination],
  template: `
    <header class="page-entete">
      <div>
        <h1>Modération</h1>
        <p class="sous-titre">Au troisième signalement, un avis est caché et attend votre décision ici.</p>
      </div>
    </header>
    <div class="onglets" role="tablist">
      @for (s of statuts; track s) {
        <button type="button" role="tab" [class.actif]="statut() === s" [attr.aria-selected]="statut() === s" (click)="choisir(s)">
          {{ libelles[s] }}
          @if (statut() === s && page(); as p) { <span class="pastille">{{ p.totalElements }}</span> }
        </button>
      }
    </div>
    @if (page(); as p) {
      <div class="avis-liste">
        @for (a of p.content; track a.id) {
          <app-avis-carte [avis]="a" [afficherProduit]="true" [afficherStatut]="true">
            @if (a.statut !== 'PUBLIE') {
              <button type="button" class="btn petit" (click)="decider(a, 'PUBLIE')">Republier</button>
            }
            @if (a.statut !== 'MASQUE') {
              <button type="button" class="btn secondaire petit" (click)="decider(a, 'MASQUE')">Masquer</button>
            }
            <button type="button" class="btn-lien" (click)="voirSignalements(a)">
              Signalements ({{ a.signalementsOuverts }} ouvert{{ (a.signalementsOuverts ?? 0) > 1 ? 's' : '' }})
            </button>
            <button type="button" class="btn-lien danger" (click)="supprimer(a)">Supprimer</button>
            @if (ouvert()?.id === a.id) {
              <ul class="liste-signalements">
                @for (s of ouvert()!.signalements; track s.id) {
                  <li><b>{{ motifs[s.motif] }}</b>{{ s.precisions ? ' : ' + s.precisions : '' }}
                    ({{ s.statut === 'OUVERT' ? 'ouvert' : s.statut === 'ACCEPTE' ? 'accepté' : 'rejeté' }}, {{ quand(s.date) }})</li>
                } @empty { <li>Aucun signalement.</li> }
              </ul>
            }
          </app-avis-carte>
        } @empty {
          <div class="vide grand">{{ statut() === 'EN_MODERATION' ? 'Rien à modérer.' : 'Aucun avis dans cette liste.' }}</div>
        }
      </div>
      <app-pagination [page]="p" (aller)="charger($event)" />
    }
  `,
})
export class AdminModeration implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);
  protected readonly statuts: StatutAvis[] = ['EN_MODERATION', 'PUBLIE', 'MASQUE'];
  protected readonly libelles = STATUTS;
  protected readonly motifs = MOTIFS;
  protected readonly statut = signal<StatutAvis>('EN_MODERATION');
  protected readonly page = signal<Page<Avis> | null>(null);
  protected readonly ouvert = signal<{ id: number; signalements: Signalement[] } | null>(null);
  protected readonly quand = dateRelative;

  ngOnInit(): void {
    this.charger(0);
  }

  protected choisir(s: StatutAvis): void {
    this.statut.set(s);
    this.page.set(null);
    this.charger(0);
  }

  protected charger(numero: number): void {
    const statut = this.statut();
    this.ouvert.set(null);
    this.api.moderation(statut, numero, 10).subscribe({
      next: (p) => { if (this.statut() === statut) this.page.set(p); }, // ignore la réponse d'un onglet quitté
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected voirSignalements(a: Avis): void {
    if (this.ouvert()?.id === a.id) {
      this.ouvert.set(null);
      return;
    }
    this.api.signalements(a.id).subscribe({
      next: (signalements) => this.ouvert.set({ id: a.id, signalements }),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected decider(a: Avis, statut: StatutAvis): void {
    this.api.changerStatut(a.id, statut).subscribe({
      next: () => { this.toast.succes(statut === 'PUBLIE' ? 'Avis republié' : 'Avis masqué'); this.charger(0); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected supprimer(a: Avis): void {
    if (!confirm(`Supprimer définitivement l'avis de ${a.auteur} ?`)) return;
    this.api.supprimer(a.id).subscribe({
      next: () => { this.toast.succes('Avis supprimé'); this.charger(0); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
