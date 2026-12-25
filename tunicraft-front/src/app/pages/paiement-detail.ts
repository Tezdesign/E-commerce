import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PaiementApi, messageErreur } from '../core/api';
import { AuthService } from '../core/auth';
import { genererFacturePdf } from '../core/facture-pdf';
import { Facture, LIBELLES_METHODE, Remboursement, Transaction } from '../core/models';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { ToastService } from '../ui/toast';
import { StatutBadge } from './statut-badge';

/**
 * Detail d'un paiement : GET /paiements/{id} + /remboursements + facture liee.
 * ADMIN : formulaire de remboursement (POST /paiements/{id}/remboursements).
 */
@Component({
  selector: 'app-paiement-detail',
  imports: [FormsModule, DecimalPipe, DatePipe, RouterLink, StatutBadge, Icon, Panel],
  template: `
    <header class="page-head reveal">
      <div>
        <a routerLink="/transactions" class="back"><app-icon name="back" [size]="15" /> Transactions</a>
        <h1>Transaction #{{ id() }}</h1>
      </div>
    </header>

    @if (erreur()) {
      <div class="alert error"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
    }

    @if (transaction(); as t) {
      <section class="detail-hero reveal" style="animation-delay: 40ms">
        <div>
          <div class="eyebrow dark">{{ t.commandeId }} · {{ t.clientId }}</div>
          <div class="detail-amount">{{ t.montant | number: '1.3-3' }} <small>{{ t.devise }}</small></div>
          <div class="muted">{{ libellesMethode[t.methode] }} · {{ t.dateCreation | date: "EEEE d MMMM y 'à' HH:mm" }}</div>
        </div>
        <div class="detail-side">
          <app-statut [statut]="t.statut" />
          @if (totalRembourse() > 0) {
            <div class="refund-meter">
              <div class="refund-meter-label">
                <span>Remboursé</span>
                <b>{{ totalRembourse() | number: '1.3-3' }} / {{ t.montant | number: '1.3-3' }}</b>
              </div>
              <div class="meter"><div class="meter-fill" [style.width.%]="(100 * totalRembourse()) / t.montant"></div></div>
            </div>
          }
        </div>
      </section>

      <div class="grid-2">
        <app-panel titre="Détails" sousTitre="GET /paiements/{id}" icone="info" [delai]="100">
          <dl class="dl">
            <dt>Commande</dt><dd>{{ t.commandeId }}</dd>
            <dt>Client</dt><dd>{{ t.clientId }}</dd>
            <dt>Reste remboursable</dt><dd><b>{{ resteRemboursable() | number: '1.3-3' }} {{ t.devise }}</b></dd>
            <dt>Référence passerelle</dt><dd><code>{{ t.referenceExterne ?? '—' }}</code></dd>
            <dt>Clé d'idempotence</dt><dd><code>{{ t.cleIdempotence }}</code></dd>
          </dl>
          @if (facture(); as f) {
            <div class="facture-box">
              <span class="facture-icon"><app-icon name="receipt" [size]="20" /></span>
              <div class="grow">
                <div class="facture-num">{{ f.numero }}</div>
                <div class="muted small">HT {{ f.montantHT | number: '1.3-3' }} · TVA {{ f.tva | number: '1.3-3' }} · TTC {{ f.montantTTC | number: '1.3-3' }}</div>
              </div>
              <button class="btn" (click)="ouvrirPdf(f)"><app-icon name="download" [size]="15" /> PDF</button>
            </div>
          }
        </app-panel>

        <app-panel titre="Historique" sousTitre="paiement et remboursements" icone="calendar" [delai]="160">
          <ol class="timeline">
            <li class="tl-item">
              <span class="tl-dot ok"><app-icon name="card" [size]="12" /></span>
              <div>
                <div class="tl-title">Paiement {{ t.statut === 'REFUSEE' ? 'refusé' : t.statut === 'EN_ATTENTE' ? 'initié' : 'encaissé' }}</div>
                <div class="tl-sub">{{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }} · {{ t.montant | number: '1.3-3' }} TND</div>
              </div>
            </li>
            @for (r of remboursements(); track r.id; let i = $index) {
              <li class="tl-item row-in" [style.animation-delay.ms]="200 + i * 80">
                <span class="tl-dot refund"><app-icon name="undo" [size]="12" /></span>
                <div>
                  <div class="tl-title">Remboursement de {{ r.montant | number: '1.3-3' }} TND</div>
                  <div class="tl-sub">{{ r.date | date: 'dd/MM/yyyy HH:mm' }} · {{ r.motif }}</div>
                </div>
              </li>
            }
          </ol>

          @if (auth.estAdmin && resteRemboursable() > 0) {
            <form class="form refund" (ngSubmit)="rembourser()">
              <h3>Effectuer un remboursement</h3>
              <div class="row-2">
                <label class="field">
                  <span>Montant (max {{ resteRemboursable() | number: '1.3-3' }})</span>
                  <div class="amount-input">
                    <input type="number" name="montant" step="0.001" min="0.001" [max]="resteRemboursable()" [(ngModel)]="montant" required />
                    <span class="currency">TND</span>
                  </div>
                </label>
                <label class="field">
                  <span>Motif</span>
                  <input name="motif" [(ngModel)]="motif" required placeholder="Article retourné" />
                </label>
              </div>
              <div class="quick">
                <button type="button" class="chip" (click)="montant = resteRemboursable()">Totalité</button>
                <button type="button" class="chip" (click)="montant = arrondi(resteRemboursable() / 2)">Moitié</button>
              </div>
              @if (erreurRemboursement()) {
                <div class="alert error pop"><app-icon name="alert" [size]="16" /> {{ erreurRemboursement() }}</div>
              }
              <button class="btn primary" type="submit" [disabled]="envoi() || !motif || !montant">
                @if (envoi()) { <span class="spinner"></span> } @else { <app-icon name="undo" [size]="15" /> }
                Rembourser
              </button>
            </form>
          } @else if (!auth.estAdmin) {
            <p class="muted small note"><app-icon name="lock" [size]="14" /> Seul un administrateur peut rembourser (rôle ADMIN, sinon 403).</p>
          }
        </app-panel>
      </div>
    } @else if (!erreur()) {
      <div class="skeleton sk-hero"></div>
    }
  `,
})
export class PaiementDetail implements OnInit {
  /** Parametre de route :id (withComponentInputBinding) */
  id = input.required<string>();

  protected auth = inject(AuthService);
  private api = inject(PaiementApi);
  private toast = inject(ToastService);

  libellesMethode = LIBELLES_METHODE;
  transaction = signal<Transaction | null>(null);
  remboursements = signal<Remboursement[]>([]);
  facture = signal<Facture | null>(null);
  erreur = signal('');
  erreurRemboursement = signal('');
  succes = signal('');
  envoi = signal(false);
  montant: number | null = null;
  motif = '';

  totalRembourse = computed(() =>
    this.remboursements().reduce((s, r) => s + Number(r.montant), 0),
  );
  resteRemboursable = computed(() => {
    const t = this.transaction();
    if (!t || (t.statut !== 'REUSSIE' && t.statut !== 'REMBOURSEE_PARTIELLEMENT')) return 0;
    return Math.max(0, Math.round((Number(t.montant) - this.totalRembourse()) * 1000) / 1000);
  });

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    const id = Number(this.id());
    this.api.detail(id).subscribe({
      next: (t) => {
        this.transaction.set(t);
        this.api.factures(this.auth.estAdmin ? t.clientId : undefined).subscribe({
          next: (fs) => this.facture.set(fs.find((f) => f.transactionId === t.id) ?? null),
          error: () => this.facture.set(null),
        });
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
    this.api.remboursements(id).subscribe({
      next: (r) => this.remboursements.set(r),
      error: () => this.remboursements.set([]),
    });
  }

  rembourser(): void {
    if (!this.montant || !this.motif) return;
    this.envoi.set(true);
    this.erreurRemboursement.set('');
    this.succes.set('');
    this.api.rembourser(Number(this.id()), Number(this.montant), this.motif).subscribe({
      next: (r) => {
        this.toast.succes('Remboursement effectué', `${Number(r.montant).toFixed(3)} TND · ${this.motif}`);
        this.montant = null;
        this.motif = '';
        this.envoi.set(false);
        this.charger();
      },
      error: (e) => {
        this.erreurRemboursement.set(messageErreur(e));
        this.toast.erreur('Remboursement refusé', messageErreur(e));
        this.envoi.set(false);
      },
    });
  }

  arrondi(n: number): number {
    return Math.round(n * 1000) / 1000;
  }

  ouvrirPdf(f: Facture): void {
    genererFacturePdf(f, this.transaction())
      .then(() => this.toast.succes('Facture téléchargée', `${f.numero}.pdf`))
      .catch(() => this.toast.erreur('Génération impossible', f.numero));
  }

}
