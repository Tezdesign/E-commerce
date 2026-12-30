// Factures : logique reprise du front du service Paiement (le PDF est celui du microservice)
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { ChangeDetectorRef, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';
import { lireNoms } from './noms';
import { Facture, METHODES, Transaction, telechargerPdf } from './transactions';

@Component({
  selector: 'app-mes-factures',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <h1>{{ admin ? 'Factures' : 'Mes factures' }}</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    @if (factures.error()) {
      <p class="erreur" role="alert">Service de paiement indisponible.</p>
    } @else if (factures.hasValue()) {
      @if (admin) {
        <div class="filtres">
          <select aria-label="Client" (change)="client.set($any($event.target).value)">
            <option value="">Tous les clients</option>
            @for (c of clients(); track c) { <option [value]="c">{{ noms.client(c) }}</option> }
          </select>
        </div>
      }
      @if (liste().length) {
        <div class="cases">
          <div class="case"><span>Total HT</span><strong>{{ totaux().ht | number: '1.3-3' }} DT</strong></div>
          <div class="case"><span>Total TVA</span><strong>{{ totaux().tva | number: '1.3-3' }} DT</strong></div>
          <div class="case"><span>Total TTC</span><strong>{{ totaux().ttc | number: '1.3-3' }} DT</strong></div>
        </div>
        <table>
          <thead>
            <tr>
              <th>Numéro</th><th>Commande</th>@if (admin) {<th>Client</th>}<th>Date</th>
              <th>HT</th><th>TVA</th><th>TTC</th><th></th>
            </tr>
          </thead>
          <tbody>
            @for (f of liste(); track f.id) {
              <tr>
                <td>{{ f.numero }}</td>
                <td><a routerLink="/transactions" [queryParams]="{ paiement: f.transactionId }" title="Voir le paiement">{{ noms.commande(f.commandeId) }}</a>&ngsp;<small>n° {{ f.commandeId }}</small></td>
                @if (admin) { <td>{{ noms.client(f.clientId) }}</td> }
                <td>{{ f.dateEmission | date: 'dd/MM/yyyy' }}</td>
                <td>{{ f.montantHT | number: '1.3-3' }}</td>
                <td>{{ f.tva | number: '1.3-3' }}</td>
                <td><strong>{{ f.montantTTC | number: '1.3-3' }} DT</strong></td>
                <td>
                  <button type="button" (click)="telecharger(f)">PDF</button>
                  <button type="button" (click)="imprimer(f)">Imprimer</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p class="vide">{{ client() ? 'Aucune facture pour ce client.' : 'Aucune facture pour le moment.' }}</p>
      }
    } @else {
      <p class="chargement">Chargement…</p>
    }
    <!-- visible seulement à l'impression : « Enregistrer au format PDF » donne la facture mise en page -->
    @if (aImprimer(); as i) {
      <section class="imprimer">
        <header>
          <div><strong class="marque">TuniCraft</strong><p>L’artisanat tunisien en ligne</p></div>
          <div><h1>Facture {{ i.facture.numero }}</h1><p>Émise le {{ i.facture.dateEmission | date: 'dd/MM/yyyy' }}</p></div>
        </header>
        <p>Client : {{ noms.client(i.facture.clientId) }}<br />Commande n° {{ i.facture.commandeId }} : {{ noms.commande(i.facture.commandeId) }}</p>
        @if (i.paiement; as p) {
          <p>
            Paiement n° {{ p.id }} par {{ methodes[p.methode] }}, le {{ p.dateCreation | date: 'dd/MM/yyyy HH:mm' }}<br />
            Référence : {{ p.referenceExterne }}
          </p>
        }
        <table>
          <tbody>
            <tr><th>Montant hors taxes</th><td>{{ i.facture.montantHT | number: '1.3-3' }} DT</td></tr>
            <tr><th>TVA</th><td>{{ i.facture.tva | number: '1.3-3' }} DT</td></tr>
            <tr><th>Total TTC</th><td><strong>{{ i.facture.montantTTC | number: '1.3-3' }} DT</strong></td></tr>
          </tbody>
        </table>
        <p>Merci de votre confiance.</p>
      </section>
    }
  `,
})
export class MesFactures {
  private readonly http = inject(HttpClient);
  protected readonly admin = inject(Keycloak).hasRealmRole('ADMIN');
  protected readonly erreur = signal('');
  protected readonly factures = httpResource<Facture[]>(() => '/factures');

  protected readonly methodes = METHODES;
  protected readonly noms = lireNoms();
  protected readonly client = signal('');
  private readonly ecran = inject(ChangeDetectorRef);
  protected readonly aImprimer = signal<{ facture: Facture; paiement: Transaction | null } | null>(null);
  protected readonly clients = computed(() =>
    this.factures.hasValue() ? [...new Set(this.factures.value().map((f) => f.clientId))] : [],
  );
  protected readonly liste = computed(() => {
    const c = this.client().trim();
    const toutes = this.factures.hasValue() ? this.factures.value() : [];
    return c ? toutes.filter((f) => f.clientId.startsWith(c)) : toutes;
  });
  protected readonly totaux = computed(() => {
    const somme = (cle: 'montantHT' | 'tva' | 'montantTTC') => this.liste().reduce((s, f) => s + f[cle], 0);
    return { ht: somme('montantHT'), tva: somme('tva'), ttc: somme('montantTTC') };
  });

  protected telecharger(f: Facture) {
    this.erreur.set('');
    telechargerPdf(this.http, f).catch((e) => this.erreur.set(messageErreur(e)));
  }

  protected async imprimer(f: Facture) {
    // sans le détail du paiement, la facture s'imprime quand même
    const paiement = await firstValueFrom(this.http.get<Transaction>(`/paiements/${f.transactionId}`)).catch(() => null);
    this.aImprimer.set({ facture: f, paiement });
    this.ecran.detectChanges();
    const titre = document.title;
    document.title = f.numero; // nom proposé pour le fichier PDF
    window.addEventListener('afterprint', () => {
      document.title = titre;
      this.aImprimer.set(null);
    }, { once: true });
    window.print();
  }
}
