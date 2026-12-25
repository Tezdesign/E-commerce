import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PaiementApi, messageErreur } from '../core/api';
import { AuthService } from '../core/auth';
import { genererFacturePdf } from '../core/facture-pdf';
import { Facture, Transaction } from '../core/models';
import { CountUp } from '../ui/count-up';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { ToastService } from '../ui/toast';

/** Factures : GET /factures?clientId= et telechargement GET /factures/{id}/pdf */
@Component({
  selector: 'app-factures',
  imports: [FormsModule, DecimalPipe, DatePipe, RouterLink, Icon, CountUp, Panel],
  template: `
    <header class="page-head reveal">
      <div>
        <h1>{{ auth.estAdmin ? 'Factures' : 'Mes factures' }}</h1>
        <p class="sub">Une facture est émise automatiquement à chaque paiement accepté (TVA 19 %).</p>
      </div>
    </header>

    @if (auth.estAdmin) {
      <section class="card toolbar reveal" style="animation-delay: 40ms">
        <form class="search-row" (ngSubmit)="charger()">
          <div class="input-icon grow">
            <app-icon name="user" [size]="16" />
            <input name="clientId" [(ngModel)]="clientId" placeholder="Filtrer par client (CLI-010) · vide = tous les clients" />
          </div>
          <button class="btn primary" type="submit">Afficher</button>
        </form>
      </section>
    }

    @if (erreur()) {
      <div class="alert error"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
    }

    <section class="tiles tiles-3 reveal" style="animation-delay: 80ms">
      <div class="tile">
        <div class="tile-label"><app-icon name="receipt" [size]="13" /> Factures émises</div>
        <div class="tile-value"><span [countUp]="factures().length"></span></div>
        <div class="tile-foot">une par paiement accepté</div>
      </div>
      <div class="tile">
        <div class="tile-label"><app-icon name="wallet" [size]="13" /> Total HT</div>
        <div class="tile-value"><span [countUp]="totalHT()" [decimales]="3"></span><small> TND</small></div>
        <div class="tile-foot">TVA {{ totalTTC() - totalHT() | number: '1.3-3' }} TND</div>
      </div>
      <div class="tile">
        <div class="tile-label"><app-icon name="trend" [size]="13" /> Total TTC</div>
        <div class="tile-value" style="color: #1f9d6a"><span [countUp]="totalTTC()" [decimales]="3"></span><small> TND</small></div>
        <div class="tile-foot up">montant facturé aux clients</div>
      </div>
    </section>

    <app-panel titre="Factures émises" sousTitre="numérotation FAC-année-000001" icone="receipt" [delai]="260" [flush]="true">
      <table class="table">
        <thead>
          <tr>
            <th>Facture</th>
            @if (auth.estAdmin) { <th>Client</th> }
            <th>Émise le</th>
            <th class="num">HT</th>
            <th class="num">TVA</th>
            <th class="num">TTC</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @if (chargement()) {
            @for (x of [1, 2, 3, 4]; track x) {
              <tr><td colspan="7"><div class="skeleton sk-line"></div></td></tr>
            }
          } @else {
            @for (f of factures(); track f.id; let i = $index) {
              <tr class="row-in" [style.animation-delay.ms]="i * 35">
                <td>
                  <div class="doc-cell">
                    <span class="doc-icon"><app-icon name="file" [size]="16" /></span>
                    <div>
                      <div class="cell-main">{{ f.numero }}</div>
                      <a class="cell-sub" [routerLink]="['/transactions', f.transactionId]">{{ f.commandeId }} · #{{ f.transactionId }}</a>
                    </div>
                  </div>
                </td>
                @if (auth.estAdmin) { <td>{{ f.clientId }}</td> }
                <td>{{ f.dateEmission | date: 'd MMM y' }}</td>
                <td class="num">{{ f.montantHT | number: '1.3-3' }}</td>
                <td class="num muted">{{ f.tva | number: '1.3-3' }}</td>
                <td class="num"><b>{{ f.montantTTC | number: '1.3-3' }}</b> <span class="muted">TND</span></td>
                <td class="num">
                  <button class="btn small" (click)="pdf(f)" [disabled]="telechargement() === f.id">
                    @if (telechargement() === f.id) { <span class="spinner small dark"></span> } @else { <app-icon name="download" [size]="14" /> }
                    PDF
                  </button>
                  <button class="btn small ghost" (click)="pdfServeur(f)" title="PDF brut renvoyé par le microservice">Serveur</button>
                </td>
              </tr>
            } @empty {
              <tr><td colspan="7"><div class="empty"><app-icon name="receipt" [size]="28" /><span>Aucune facture pour le moment.</span></div></td></tr>
            }
          }
        </tbody>
      </table>
    </app-panel>
  `,
})
export class Factures implements OnInit {
  protected auth = inject(AuthService);
  private api = inject(PaiementApi);
  private toast = inject(ToastService);

  clientId = '';
  factures = signal<Facture[]>([]);
  chargement = signal(false);
  erreur = signal('');
  telechargement = signal<number | null>(null);

  totalHT = computed(() => this.factures().reduce((s, f) => s + Number(f.montantHT), 0));
  totalTTC = computed(() => this.factures().reduce((s, f) => s + Number(f.montantTTC), 0));

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set('');
    this.api.factures(this.auth.estAdmin ? this.clientId.trim() || undefined : undefined).subscribe({
      next: (f) => {
        this.factures.set([...f].sort((a, b) => b.id - a.id));
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.chargement.set(false);
      },
    });
  }

  /** Facture mise en page, generee dans le navigateur a partir des donnees de la facture et du paiement */
  pdf(f: Facture): void {
    this.telechargement.set(f.id);
    this.api.detail(f.transactionId).subscribe({
      next: (t) => this.generer(f, t),
      error: () => this.generer(f, null),
    });
  }

  /** PDF d'origine renvoye par le microservice (GET /factures/{id}/pdf) */
  pdfServeur(f: Facture): void {
    this.api.facturePdf(f.id).subscribe({
      next: (blob) => window.open(URL.createObjectURL(blob), '_blank'),
      error: (e) => this.toast.erreur('PDF serveur indisponible', messageErreur(e)),
    });
  }

  private generer(f: Facture, t: Transaction | null): void {
    genererFacturePdf(f, t)
      .then(() => this.toast.succes('Facture téléchargée', `${f.numero}.pdf`))
      .catch(() => this.toast.erreur('Génération impossible', f.numero))
      .finally(() => this.telechargement.set(null));
  }
}
