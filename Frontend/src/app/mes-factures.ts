// Factures : logique reprise du front du service Paiement (le PDF est celui du microservice)
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';

interface Facture {
  id: number;
  numero: string;
  commandeId: string;
  clientId: string;
  montantHT: number;
  tva: number;
  montantTTC: number;
  dateEmission: string;
}

@Component({
  selector: 'app-mes-factures',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h1>{{ admin ? 'Factures' : 'Mes factures' }}</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    @if (factures.error()) {
      <p class="erreur" role="alert">Service de paiement indisponible.</p>
    } @else if (factures.hasValue()) {
      @if (factures.value().length) {
        <table>
          <thead>
            <tr>
              <th>Numéro</th><th>Commande</th>@if (admin) {<th>Client</th>}<th>Date</th>
              <th>HT</th><th>TVA</th><th>TTC</th><th></th>
            </tr>
          </thead>
          <tbody>
            @for (f of factures.value(); track f.id) {
              <tr>
                <td>{{ f.numero }}</td>
                <td>n° {{ f.commandeId }}</td>
                @if (admin) { <td [title]="f.clientId">{{ f.clientId.slice(0, 8) }}</td> }
                <td>{{ f.dateEmission | date: 'dd/MM/yyyy' }}</td>
                <td>{{ f.montantHT | number: '1.3-3' }}</td>
                <td>{{ f.tva | number: '1.3-3' }}</td>
                <td><strong>{{ f.montantTTC | number: '1.3-3' }} DT</strong></td>
                <td><button type="button" (click)="telecharger(f)">PDF</button></td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p class="vide">Aucune facture pour le moment.</p>
      }
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
})
export class MesFactures {
  private readonly http = inject(HttpClient);
  protected readonly admin = inject(Keycloak).hasRealmRole('ADMIN');
  protected readonly erreur = signal('');
  protected readonly factures = httpResource<Facture[]>(() => '/factures');

  protected telecharger(f: Facture) {
    this.erreur.set('');
    // Passe par HttpClient : un simple lien n'enverrait pas le jeton
    this.http.get(`/factures/${f.id}/pdf`, { responseType: 'blob' }).subscribe({
      next: (pdf) => {
        const lien = document.createElement('a');
        lien.href = URL.createObjectURL(pdf);
        lien.download = `${f.numero}.pdf`;
        lien.click();
        URL.revokeObjectURL(lien.href);
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
