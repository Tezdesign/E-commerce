import { Component, OnInit, computed, inject, input, numberAttribute, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import Keycloak from 'keycloak-js';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { Avis, NoteDetail, Page, TriAvis } from './models';
import { ToastService } from '../notifications/core/etat.service';
import { AvisCarte } from './avis-carte';
import { AvisFormulaire } from './avis-formulaire';
import { Etoiles } from './etoiles';
import { nombreAvisTexte, noteTexte, pourcentage } from './format';
import { Pagination } from './pagination';
import { Signaler } from './signaler';

/** Avis d'un produit : note, répartition, filtre, tri, formulaire, signalement. */
@Component({
  selector: 'app-avis-produit',
  imports: [FormsModule, RouterLink, AvisCarte, AvisFormulaire, Etoiles, Pagination, Signaler],
  template: `
    @if (erreur(); as e) {
      <div class="vide grand">{{ e }}</div>
    } @else if (detail(); as d) {
      <h2>Avis des clients</h2>
      <div class="fiche">
        <aside class="carte resume">
          <div class="moyenne">
            <span class="chiffre">{{ note(d.moyenne) }}</span>
            <div><app-etoiles [note]="d.moyenne" /><small>{{ nombre(d.nombreAvis) }}</small></div>
          </div>
          <div class="barres" role="group" aria-label="Filtrer par note">
            @for (n of [5, 4, 3, 2, 1]; track n) {
              <button type="button" class="barre" [class.active]="filtre() === n" [attr.aria-pressed]="filtre() === n"
                      [attr.aria-label]="n + ' étoiles : ' + d.repartition[n] + ' avis'" (click)="filtrer(n)">
                <span>{{ n }} ★</span>
                <span class="piste"><span class="remplie" [style.width.%]="part(d.repartition[n], d.nombreAvis)"></span></span>
                <span class="nombre">{{ d.repartition[n] }}</span>
              </button>
            }
          </div>
          @if (filtre()) {
            <button type="button" class="btn-lien" (click)="filtrer(filtre()!)">Afficher toutes les notes</button>
          }
        </aside>

        <section>
          @if (!connecte) {
            <p class="info">Vous avez reçu ce produit ?
              <button type="button" class="btn-lien" (click)="connexion()">Connectez-vous</button> pour donner votre avis.</p>
          } @else if (client && (enEdition() || !monAvis()) && monAvisCharge()) {
            <app-avis-formulaire [produitId]="produitId()" [avis]="enEdition()" (enregistre)="apresEnregistrement()"
                                 (annule)="enEdition.set(null)" />
          }
          @if (monAvis(); as m) {
            @if (m.statut !== 'PUBLIE') {
              <p class="info">Votre avis est {{ m.statut === 'MASQUE' ? 'masqué' : 'en cours de vérification' }} :
                il n'est pas visible par les autres clients. <a routerLink="/mes-avis">Voir mes avis</a></p>
            }
          }

          <div class="barre-outils">
            <h2>{{ filtre() ? 'Avis à ' + filtre() + ' étoile' + (filtre() === 1 ? '' : 's') : 'Tous les avis' }}</h2>
            <label>Trier
              <select name="tri" [ngModel]="tri()" (ngModelChange)="trier($event)">
                <option value="RECENTS">Les plus récents</option>
                <option value="MEILLEURES_NOTES">Les meilleures notes</option>
                <option value="MOINS_BONNES_NOTES">Les moins bonnes notes</option>
              </select>
            </label>
          </div>
          @if (page(); as p) {
            <div class="avis-liste">
              @for (a of p.content; track a.id) {
                <app-avis-carte [avis]="a">
                  @if (a.deMoi) {
                    <ng-container ngProjectAs="button">
                      <button type="button" class="btn-lien" (click)="editer(a)">Modifier</button>
                      <button type="button" class="btn-lien danger" (click)="supprimer(a)">Supprimer</button>
                    </ng-container>
                  } @else if (connecte && !signales().has(a.id)) {
                    <button type="button" class="btn-lien" (click)="signale.set(a.id)">Signaler</button>
                  }
                  @if (signale() === a.id) {
                    <app-signaler [avisId]="a.id" (ferme)="apresSignalement(a.id, $event)" />
                  }
                </app-avis-carte>
              } @empty {
                <div class="vide grand">{{ filtre() ? 'Aucun avis avec cette note.' : 'Aucun avis pour le moment. Soyez le premier !' }}</div>
              }
            </div>
            <app-pagination [page]="p" (aller)="chargerAvis($event)" />
          }
        </section>
      </div>
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
})
export class AvisProduit implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);
  private readonly keycloak = inject(Keycloak);
  protected readonly connecte = !!this.keycloak.authenticated;
  protected readonly client = !!this.keycloak.hasRealmRole('CLIENT');

  readonly produitId = input.required({ transform: numberAttribute });

  protected readonly detail = signal<NoteDetail | null>(null);
  protected readonly page = signal<Page<Avis> | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly filtre = signal<number | null>(null);
  protected readonly tri = signal<TriAvis>('RECENTS');
  protected readonly enEdition = signal<Avis | null>(null);
  protected readonly signale = signal<number | null>(null);
  protected readonly signales = signal(new Set<number>());
  private readonly mesAvis = signal<Avis[] | null>(null);
  protected readonly monAvisCharge = computed(() => this.mesAvis() !== null);
  protected readonly monAvis = computed(() => this.mesAvis()?.find((a) => a.produitId === this.produitId()) ?? null);

  protected readonly note = noteTexte;
  protected readonly nombre = nombreAvisTexte;
  protected readonly part = pourcentage;

  ngOnInit(): void {
    this.toutCharger();
  }

  private toutCharger(): void {
    this.api.noteProduit(this.produitId()).subscribe({
      next: (d) => this.detail.set(d),
      // 404 : produit encore inconnu d'Avis (créé avant son arrivée) : aucun avis, mais on peut en donner un
      error: (e) => e.status === 404
        ? this.detail.set({ produitId: this.produitId(), produitNom: null, moyenne: null, nombreAvis: 0, repartition: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 } })
        : this.erreur.set(messageErreur(e)),
    });
    this.chargerAvis(0);
    if (this.client) {
      // 50 derniers avis du client : si celui-ci est plus ancien, le backend répondra 409 à la publication
      this.api.mesAvis(0, 50).subscribe({
        next: (p) => this.mesAvis.set(p.content),
        error: () => this.mesAvis.set([]),
      });
    }
  }

  protected chargerAvis(page: number): void {
    this.api.lister({
      produitId: this.produitId(), note: this.filtre() ?? undefined, tri: this.tri(), page, size: 10,
    }).subscribe({ next: (p) => this.page.set(p), error: (e) => this.toast.erreur(messageErreur(e)) });
  }

  /** Cliquer une deuxième fois sur la même barre retire le filtre. */
  protected filtrer(n: number): void {
    this.filtre.set(this.filtre() === n ? null : n);
    this.chargerAvis(0);
  }

  protected trier(tri: TriAvis): void {
    this.tri.set(tri);
    this.chargerAvis(0);
  }

  protected editer(a: Avis): void {
    this.enEdition.set(a);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected apresEnregistrement(): void {
    this.enEdition.set(null);
    this.filtre.set(null);
    this.toutCharger();
  }

  protected supprimer(a: Avis): void {
    if (!confirm('Supprimer définitivement votre avis ?')) return;
    this.api.supprimer(a.id).subscribe({
      next: () => { this.toast.succes('Avis supprimé'); this.apresEnregistrement(); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected apresSignalement(id: number, envoye: boolean): void {
    this.signale.set(null);
    if (envoye) {
      this.signales.update((s) => new Set(s).add(id));
      this.toutCharger(); // au 3e signalement, l'avis disparaît et la moyenne change
    }
  }

  protected connexion(): void {
    this.keycloak.login({ redirectUri: location.href });
  }
}
