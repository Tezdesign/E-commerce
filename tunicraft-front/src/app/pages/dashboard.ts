import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { PaiementApi, messageErreur } from '../core/api';
import { AuthService } from '../core/auth';
import { Facture, LIBELLES_METHODE, LIBELLES_STATUT, MethodePaiement, STATUTS, Sante, Transaction } from '../core/models';
import { AreaChart, Serie } from '../ui/area-chart';
import { CountUp } from '../ui/count-up';
import { Donut, Part } from '../ui/donut';
import { Gauge } from '../ui/gauge';
import { Barre, HBars } from '../ui/hbars';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { StatutBadge } from './statut-badge';

interface Service {
  nom: string;
  icone: string;
  etat: 'UP' | 'DOWN' | 'INCONNU';
  detail: string;
}

type Periode = 'jour' | '7' | '14';

export const COULEURS_STATUT: Record<string, string> = {
  REUSSIE: '#1f9d6a',
  EN_ATTENTE: '#e0a030',
  REFUSEE: '#d9534f',
  REMBOURSEE_PARTIELLEMENT: '#3b82c4',
  REMBOURSEE: '#8b6fd6',
};

const COULEURS_METHODE: Record<MethodePaiement, string> = {
  CARTE_BANCAIRE: '#1d64a0',
  E_DINAR: '#26b99a',
  VIREMENT: '#c2553a',
};

const encaissee = (t: Transaction) => t.statut !== 'REFUSEE' && t.statut !== 'EN_ATTENTE';

/**
 * Tableau de bord (style console d'administration) : chiffres cles, activite dans le temps,
 * repartitions, taux de reussite, sante des services (Actuator), activite recente et factures.
 */
@Component({
  selector: 'app-dashboard',
  imports: [DecimalPipe, DatePipe, RouterLink, StatutBadge, CountUp, Donut, Icon, Panel, AreaChart, Gauge, HBars],
  template: `
    <!-- Bandeau de chiffres cles -->
    <section class="tiles reveal">
      @for (k of tuiles(); track k.label; let i = $index) {
        <div class="tile" [style.animation-delay.ms]="i * 70">
          <div class="tile-label"><app-icon [name]="k.icone" [size]="13" /> {{ k.label }}</div>
          <div class="tile-value" [style.color]="k.couleur">
            <span [countUp]="k.valeur" [decimales]="k.decimales"></span>@if (k.unite) {<small>{{ k.unite }}</small>}
          </div>
          <div class="tile-foot" [class.up]="k.tendance > 0">
            @if (k.tendance > 0) { <span class="arrow">▲</span> }
            {{ k.pied }}
          </div>
        </div>
      }
    </section>

    @if (erreur()) {
      <div class="alert error"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
    }

    <!-- Activite + repartition par statut -->
    <section class="panel-hero reveal" style="animation-delay: 120ms">
      <div class="ph-main">
        <div class="ph-head">
          <div>
            <h2>Activité des paiements <small>{{ periode() === 'jour' ? "aujourd'hui, par heure" : periode() + ' derniers jours' }}</small></h2>
          </div>
          <div class="segmented">
            <button [class.active]="periode() === 'jour'" (click)="periode.set('jour')">Aujourd'hui</button>
            <button [class.active]="periode() === '7'" (click)="periode.set('7')">7 jours</button>
            <button [class.active]="periode() === '14'" (click)="periode.set('14')">14 jours</button>
          </div>
        </div>
        @if (chargement() && !transactions().length) {
          <div class="skeleton sk-chart"></div>
        } @else {
          @switch (periode()) {
            @case ('jour') { <app-area-chart [series]="activite().series" [etiquettes]="activite().etiquettes" unite="TND" /> }
            @case ('7') { <app-area-chart [series]="activite().series" [etiquettes]="activite().etiquettes" unite="TND" /> }
            @default { <app-area-chart [series]="activite().series" [etiquettes]="activite().etiquettes" unite="TND" /> }
          }
        }
      </div>
      <aside class="ph-side">
        <h3>Répartition par statut</h3>
        <app-hbars [barres]="barresStatut()" />
        <div class="ph-total">
          <span>Montant moyen</span>
          <b>{{ panierMoyen() | number: '1.3-3' }} TND</b>
        </div>
      </aside>
    </section>

    <!-- Trois panneaux -->
    <div class="grid-3">
      <app-panel [titre]="auth.estAdmin ? 'Meilleurs clients' : 'Mes plus gros achats'" sousTitre="en TND" icone="users" [delai]="200">
        <app-hbars [barres]="topClients()" format="1.3-3" couleur="#26b99a" />
      </app-panel>

      <app-panel titre="Moyens de paiement" sousTitre="part des transactions" icone="pie" [delai]="260">
        <app-donut [parts]="partsMethode()" legendeCentre="paiements" />
      </app-panel>

      <app-panel titre="Taux de réussite" sousTitre="hors attente" icone="trend" [delai]="320">
        <app-gauge [valeur]="tauxReussite()" libelle="Paiements acceptés" />
        <ul class="mini-services">
          @for (s of services(); track s.nom) {
            <li [class]="'etat-' + s.etat">
              <span class="pulse"></span>
              <app-icon [name]="s.icone" [size]="14" />
              <span class="grow">{{ s.nom }}</span>
              <b>{{ s.etat === 'INCONNU' ? '…' : s.etat }}</b>
            </li>
          }
        </ul>
      </app-panel>
    </div>

    <!-- Activite recente + factures -->
    <div class="grid-2-1">
      <app-panel titre="Activité récente" sousTitre="dernières opérations" icone="activity" [delai]="380">
        <a panel-actions routerLink="/transactions" class="tool-link">Tout voir</a>
        <ol class="feed">
          @for (t of derniers(); track t.id; let i = $index) {
            <li class="feed-item row-in" [style.animation-delay.ms]="420 + i * 60" [routerLink]="['/transactions', t.id]">
              <span class="feed-dot" [style.background]="couleurs[t.statut]"></span>
              <div class="feed-body">
                <div class="feed-title">
                  {{ t.statut === 'REFUSEE' ? 'Paiement refusé' : t.statut.startsWith('REMB') ? 'Paiement remboursé' : t.statut === 'EN_ATTENTE' ? 'Paiement en attente' : 'Paiement encaissé' }}
                  — {{ t.commandeId }}
                </div>
                <div class="feed-meta">
                  <app-icon name="calendar" [size]="12" /> {{ t.dateCreation | date: 'd MMM y, HH:mm' }}
                  · {{ t.clientId }} · {{ libellesMethode[t.methode] }}
                </div>
              </div>
              <div class="feed-right">
                <b>{{ t.montant | number: '1.3-3' }} TND</b>
                <app-statut [statut]="t.statut" />
              </div>
            </li>
          } @empty {
            @if (chargement()) {
              @for (x of [1, 2, 3, 4]; track x) { <li class="skeleton sk-row"></li> }
            } @else {
              <li class="empty"><app-icon name="wallet" [size]="26" /><span>Aucune activité.</span></li>
            }
          }
        </ol>
      </app-panel>

      <app-panel titre="Dernières factures" sousTitre="TVA 19 %" icone="receipt" [delai]="440" [flush]="true">
        <a panel-actions routerLink="/facturation" class="tool-link">Toutes</a>
        <table class="table compact-table">
          <tbody>
            @for (f of factures(); track f.id; let i = $index) {
              <tr class="row-in" [style.animation-delay.ms]="480 + i * 50">
                <td>
                  <div class="cell-main">{{ f.numero }}</div>
                  <div class="cell-sub">{{ f.commandeId }} · {{ f.dateEmission | date: 'd MMM' }}</div>
                </td>
                <td class="num"><b>{{ f.montantTTC | number: '1.3-3' }}</b></td>
              </tr>
            } @empty {
              <tr><td class="muted center">Aucune facture.</td></tr>
            }
          </tbody>
        </table>
      </app-panel>
    </div>
  `,
})
export class Dashboard implements OnInit {
  protected auth = inject(AuthService);
  private api = inject(PaiementApi);

  couleurs = COULEURS_STATUT;
  libellesMethode = LIBELLES_METHODE;
  chargement = signal(false);
  erreur = signal('');
  transactions = signal<Transaction[]>([]);
  factures = signal<Facture[]>([]);
  periode = signal<Periode>('14');
  services = signal<Service[]>([
    { nom: 'API Gateway', icone: 'route', etat: 'INCONNU', detail: '' },
    { nom: 'Paiement', icone: 'server', etat: 'INCONNU', detail: '' },
    { nom: 'Passerelle', icone: 'card', etat: 'INCONNU', detail: '' },
    { nom: 'MySQL', icone: 'database', etat: 'INCONNU', detail: '' },
  ]);

  private encaissees = computed(() => this.transactions().filter(encaissee));
  encaisse = computed(() => this.encaissees().reduce((s, t) => s + Number(t.montant), 0));
  panierMoyen = computed(() => (this.encaissees().length ? this.encaisse() / this.encaissees().length : 0));
  tauxReussite = computed(() => {
    const finies = this.transactions().filter((t) => t.statut !== 'EN_ATTENTE');
    return finies.length ? (100 * finies.filter((t) => t.statut !== 'REFUSEE').length) / finies.length : 0;
  });
  private aujourdhui = computed(() => {
    const j = new Date().toDateString();
    return this.transactions().filter((t) => new Date(t.dateCreation).toDateString() === j);
  });

  tuiles = computed(() => {
    const auj = this.aujourdhui();
    const encAuj = auj.filter(encaissee).reduce((s, t) => s + Number(t.montant), 0);
    const clients = new Set(this.transactions().map((t) => t.clientId)).size;
    return [
      { label: 'Transactions', icone: 'list', valeur: this.transactions().length, decimales: 0, unite: '', couleur: '', tendance: auj.length, pied: `${auj.length} aujourd'hui` },
      { label: 'Montant encaissé', icone: 'wallet', valeur: this.encaisse(), decimales: 3, unite: ' TND', couleur: '#1f9d6a', tendance: encAuj, pied: `${encAuj.toFixed(3)} TND aujourd'hui` },
      { label: 'Panier moyen', icone: 'card', valeur: this.panierMoyen(), decimales: 3, unite: ' TND', couleur: '', tendance: 0, pied: 'par paiement encaissé' },
      { label: 'Taux de réussite', icone: 'trend', valeur: this.tauxReussite(), decimales: 0, unite: ' %', couleur: '', tendance: 0, pied: 'hors paiements en attente' },
      { label: 'Remboursées', icone: 'undo', valeur: this.transactions().filter((t) => t.statut.startsWith('REMBOURSEE')).length, decimales: 0, unite: '', couleur: '#8b6fd6', tendance: 0, pied: 'totales ou partielles' },
      { label: this.auth.estAdmin ? 'Clients actifs' : 'Commandes', icone: 'users', valeur: this.auth.estAdmin ? clients : new Set(this.transactions().map((t) => t.commandeId)).size, decimales: 0, unite: '', couleur: '', tendance: 0, pied: this.auth.estAdmin ? 'ayant au moins un paiement' : 'commandes distinctes' },
    ];
  });

  /** Montants encaisses et refuses, par heure (aujourd'hui) ou par jour (7 ou 14 jours) */
  activite = computed<{ series: Serie[]; etiquettes: string[] }>(() => {
    const tx = this.transactions();
    const p = this.periode();
    let cles: string[];
    let etiquettes: string[];
    let cle: (d: Date) => string;
    if (p === 'jour') {
      const j = new Date().toDateString();
      cles = Array.from({ length: 24 }, (_, h) => `${j}|${h}`);
      etiquettes = Array.from({ length: 24 }, (_, h) => `${String(h).padStart(2, '0')}h`);
      cle = (d) => `${d.toDateString()}|${d.getHours()}`;
    } else {
      const n = Number(p);
      const jours = Array.from({ length: n }, (_, i) => {
        const d = new Date();
        d.setDate(d.getDate() - (n - 1 - i));
        return d;
      });
      cles = jours.map((d) => d.toDateString());
      etiquettes = jours.map((d) => d.toLocaleDateString('fr-FR', { day: '2-digit', month: 'short' }));
      cle = (d) => d.toDateString();
    }
    const somme = (filtre: (t: Transaction) => boolean) =>
      cles.map((k) =>
        tx.filter((t) => filtre(t) && cle(new Date(t.dateCreation)) === k).reduce((s, t) => s + Number(t.montant), 0),
      );
    return {
      etiquettes,
      series: [
        { nom: 'Encaissé', couleur: '#26b99a', valeurs: somme(encaissee) },
        { nom: 'Refusé ou en attente', couleur: '#3b6f8f', valeurs: somme((t) => !encaissee(t)) },
      ],
    };
  });

  barresStatut = computed<Barre[]>(() =>
    STATUTS.map((s) => ({
      libelle: LIBELLES_STATUT[s],
      valeur: this.transactions().filter((t) => t.statut === s).length,
      couleur: COULEURS_STATUT[s],
    })),
  );

  topClients = computed<Barre[]>(() => {
    const cleDe = (t: Transaction) => (this.auth.estAdmin ? t.clientId : t.commandeId);
    const sommes = new Map<string, number>();
    for (const t of this.encaissees()) sommes.set(cleDe(t), (sommes.get(cleDe(t)) ?? 0) + Number(t.montant));
    return [...sommes.entries()]
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([libelle, valeur]) => ({ libelle, valeur }));
  });

  partsMethode = computed<Part[]>(() =>
    (Object.keys(COULEURS_METHODE) as MethodePaiement[]).map((m) => ({
      libelle: LIBELLES_METHODE[m],
      valeur: this.transactions().filter((t) => t.methode === m).length,
      couleur: COULEURS_METHODE[m],
    })),
  );

  derniers = computed(() => [...this.transactions()].sort((a, b) => b.id - a.id).slice(0, 6));

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set('');

    this.api.listerTout().subscribe({
      next: (tx) => {
        this.transactions.set(tx);
        // Si toute l'activite est du jour meme, la vue par heure est plus parlante
        const jours = new Set(tx.map((t) => new Date(t.dateCreation).toDateString()));
        if (jours.size <= 1 && tx.length) this.periode.set('jour');
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.chargement.set(false);
      },
    });

    this.api.factures().subscribe({
      next: (f) => this.factures.set([...f].sort((a, b) => b.id - a.id).slice(0, 6)),
      error: () => this.factures.set([]),
    });

    this.api
      .santeGateway()
      .pipe(catchError(() => of<Sante>({ status: 'DOWN' })))
      .subscribe((s) => this.majService('API Gateway', s.status));

    this.api
      .santePaiement()
      // Actuator renvoie 503 quand le service est DOWN : le corps contient quand meme le detail
      .pipe(catchError((e) => of<Sante>(e?.error?.status ? e.error : { status: 'DOWN' })))
      .subscribe((s) => {
        this.majService('Paiement', s.status);
        this.majService('Passerelle', s.components?.['passerelle']?.status ?? 'INCONNU');
        this.majService('MySQL', s.components?.['db']?.status ?? 'INCONNU');
      });
  }

  private majService(nom: string, etat: string): void {
    const e = etat === 'UP' || etat === 'DOWN' ? etat : 'INCONNU';
    this.services.update((l) => l.map((s) => (s.nom === nom ? { ...s, etat: e } : s)));
  }
}
