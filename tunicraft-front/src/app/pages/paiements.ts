import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PaiementApi, messageErreur } from '../core/api';
import { AuthService } from '../core/auth';
import { LIBELLES_METHODE, LIBELLES_STATUT, Page, STATUTS, StatutTransaction, Transaction } from '../core/models';
import { CountUp } from '../ui/count-up';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { COULEURS_STATUT } from './dashboard';
import { StatutBadge } from './statut-badge';

/**
 * Liste paginee : GET /paiements?commandeId=&clientId=&statut=&page=&size=
 * Un CLIENT ne voit que ses paiements : le serveur impose le filtre, meme si on change l'URL.
 */
@Component({
  selector: 'app-paiements',
  imports: [FormsModule, DecimalPipe, DatePipe, RouterLink, StatutBadge, Icon, Panel, CountUp],
  template: `
    <header class="page-head reveal">
      <div>
        <h1>{{ auth.estAdmin ? 'Transactions' : 'Mes paiements' }}</h1>
        <p class="sub">{{ page()?.totalElements ?? 0 }} transaction(s) · triées de la plus récente à la plus ancienne</p>
      </div>
      <a class="btn primary" routerLink="/payer"><app-icon name="plus" [size]="16" /> Nouveau paiement</a>
    </header>

    <section class="tiles tiles-5 reveal" style="animation-delay: 40ms">
      @for (st of resume(); track st.statut) {
        <button class="tile tile-btn" [class.selected]="statut === st.statut" (click)="filtrer(statut === st.statut ? '' : st.statut)">
          <div class="tile-label"><span class="chip-dot" [style.background]="couleurs[st.statut]"></span> {{ libellesStatut[st.statut] }}</div>
          <div class="tile-value" [style.color]="couleurs[st.statut]"><span [countUp]="st.nombre"></span></div>
          <div class="tile-foot">{{ st.montant | number: '1.3-3' }} TND</div>
        </button>
      }
    </section>

    <section class="card toolbar reveal" style="animation-delay: 60ms">
      <form class="search-row" (ngSubmit)="rechercher()">
        <div class="input-icon grow">
          <app-icon name="search" [size]="16" />
          <input name="commandeId" [(ngModel)]="commandeId" placeholder="Rechercher une commande (CMD-1001)" />
        </div>
        @if (auth.estAdmin) {
          <div class="input-icon">
            <app-icon name="user" [size]="16" />
            <input name="clientId" [(ngModel)]="clientId" placeholder="Client (CLI-010)" />
          </div>
        }
        <button class="btn primary" type="submit">Rechercher</button>
        @if (commandeId || clientId || statut) {
          <button class="btn ghost" type="button" (click)="effacer()"><app-icon name="x" [size]="14" /> Effacer</button>
        }
      </form>
      <div class="chips">
        <button class="chip" [class.active]="!statut" (click)="filtrer('')">Tous</button>
        @for (s of statuts; track s) {
          <button class="chip" [class.active]="statut === s" (click)="filtrer(s)">
            <span class="chip-dot" [style.background]="couleurs[s]"></span>{{ libellesStatut[s] }}
          </button>
        }
      </div>
    </section>

    @if (erreur()) {
      <div class="alert error"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
    }

    <app-panel [titre]="auth.estAdmin ? 'Liste des transactions' : 'Historique'" [sousTitre]="'page ' + (numero() + 1) + ' / ' + (page()?.totalPages || 1)" icone="list" [delai]="120" [flush]="true">
      <table class="table">
        <thead>
          <tr>
            <th>Transaction</th>
            @if (auth.estAdmin) { <th>Client</th> }
            <th>Moyen</th>
            <th>Date</th>
            <th class="num">Montant</th>
            <th>Statut</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @if (chargement()) {
            @for (x of [1, 2, 3, 4, 5]; track x) {
              <tr><td colspan="7"><div class="skeleton sk-line"></div></td></tr>
            }
          } @else {
            @for (t of page()?.content ?? []; track t.id; let i = $index) {
              <tr class="clickable row-in" [routerLink]="['/transactions', t.id]" [style.animation-delay.ms]="i * 35">
                <td>
                  <div class="cell-main">{{ t.commandeId }}</div>
                  <div class="cell-sub">#{{ t.id }}</div>
                </td>
                @if (auth.estAdmin) {
                  <td><span class="client-tag"><span class="mini-avatar">{{ t.clientId.slice(-2) }}</span>{{ t.clientId }}</span></td>
                }
                <td>{{ libellesMethode[t.methode] }}</td>
                <td>
                  <div>{{ t.dateCreation | date: 'd MMM y' }}</div>
                  <div class="cell-sub">{{ t.dateCreation | date: 'HH:mm' }}</div>
                </td>
                <td class="num"><b>{{ t.montant | number: '1.3-3' }}</b> <span class="muted">TND</span></td>
                <td><app-statut [statut]="t.statut" /></td>
                <td class="num row-arrow"><app-icon name="chevron" [size]="16" /></td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7">
                  <div class="empty">
                    <app-icon name="search" [size]="28" />
                    <span>Aucune transaction ne correspond à ces critères.</span>
                  </div>
                </td>
              </tr>
            }
          }
        </tbody>
      </table>

      @if ((page()?.totalPages ?? 0) > 1) {
        <div class="pager">
          <button class="btn ghost" (click)="aller(numero() - 1)" [disabled]="numero() === 0">Précédent</button>
          <div class="pages">
            @for (n of pages(); track n) {
              <button class="page-btn" [class.active]="n === numero()" (click)="aller(n)">{{ n + 1 }}</button>
            }
          </div>
          <button class="btn ghost" (click)="aller(numero() + 1)" [disabled]="numero() + 1 >= (page()?.totalPages ?? 0)">Suivant</button>
        </div>
      }
    </app-panel>
  `,
})
export class Paiements implements OnInit {
  protected auth = inject(AuthService);
  private api = inject(PaiementApi);

  statuts = STATUTS;
  couleurs = COULEURS_STATUT;
  libellesStatut = LIBELLES_STATUT;
  libellesMethode = LIBELLES_METHODE;

  commandeId = '';
  clientId = '';
  statut: StatutTransaction | '' = '';

  page = signal<Page<Transaction> | null>(null);
  numero = signal(0);
  chargement = signal(false);
  erreur = signal('');

  /** Resume par statut (toutes les transactions visibles par l'utilisateur) */
  private toutes = signal<Transaction[]>([]);
  resume = computed(() =>
    STATUTS.map((s) => {
      const l = this.toutes().filter((t) => t.statut === s);
      return { statut: s, nombre: l.length, montant: l.reduce((x, t) => x + Number(t.montant), 0) };
    }),
  );

  ngOnInit(): void {
    this.charger();
    this.api.listerTout().subscribe({ next: (tx) => this.toutes.set(tx), error: () => {} });
  }

  pages(): number[] {
    return Array.from({ length: this.page()?.totalPages ?? 0 }, (_, i) => i);
  }

  rechercher(): void {
    this.numero.set(0);
    this.charger();
  }

  filtrer(s: StatutTransaction | ''): void {
    this.statut = s;
    this.rechercher();
  }

  effacer(): void {
    this.commandeId = '';
    this.clientId = '';
    this.statut = '';
    this.rechercher();
  }

  aller(n: number): void {
    this.numero.set(n);
    this.charger();
  }

  private charger(): void {
    this.chargement.set(true);
    this.erreur.set('');
    this.api
      .lister({
        commandeId: this.commandeId,
        clientId: this.auth.estAdmin ? this.clientId : undefined,
        statut: this.statut,
        page: this.numero(),
        size: 10,
      })
      .subscribe({
        next: (p) => {
          this.page.set(p);
          this.chargement.set(false);
        },
        error: (e) => {
          this.erreur.set(messageErreur(e));
          this.chargement.set(false);
        },
      });
  }
}
