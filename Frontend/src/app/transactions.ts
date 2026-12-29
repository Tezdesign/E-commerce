// Transactions, détail et remboursement : logique reprise du front du service Paiement
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';

export interface Transaction {
  id: number;
  commandeId: string;
  clientId: string;
  montant: number;
  methode: keyof typeof METHODES;
  statut: keyof typeof STATUTS;
  referenceExterne: string | null;
  dateCreation: string;
}

interface Remboursement {
  id: number;
  montant: number;
  motif: string;
  date: string;
}

export const METHODES = { CARTE_BANCAIRE: 'Carte bancaire', E_DINAR: 'E-dinar', VIREMENT: 'Virement' };
export const STATUTS = {
  REUSSIE: 'Réussie',
  EN_ATTENTE: 'En attente',
  REFUSEE: 'Refusée',
  REMBOURSEE_PARTIELLEMENT: 'Remboursée en partie',
  REMBOURSEE: 'Remboursée',
};

/** Ce qui peut encore être remboursé, arrondi au millime. Le serveur revérifie. */
export function resteRemboursable(
  t: Pick<Transaction, 'montant' | 'statut'>,
  rembourses: Pick<Remboursement, 'montant'>[],
) {
  if (t.statut !== 'REUSSIE' && t.statut !== 'REMBOURSEE_PARTIELLEMENT') return 0;
  const reste = rembourses.reduce((r, x) => r - x.montant, t.montant);
  return Math.max(0, Math.round(reste * 1000) / 1000);
}

@Component({
  selector: 'app-transactions',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h1>{{ admin ? 'Transactions' : 'Mes paiements' }}</h1>
    <div class="filtres">
      <select aria-label="Statut" (change)="filtrer($any($event.target).value)">
        <option value="">Tous les statuts</option>
        @for (s of statuts; track s[0]) { <option [value]="s[0]">{{ s[1] }}</option> }
      </select>
      <button type="button" (click)="liste.reload()">Actualiser</button>
    </div>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    @if (liste.error()) {
      <p class="erreur" role="alert">Service de paiement indisponible.</p>
    } @else if (liste.hasValue()) {
      @if (liste.value().content.length) {
        <table>
          <thead>
            <tr>
              <th>Commande</th>@if (admin) {<th>Client</th>}<th>Date</th><th>Montant</th>
              <th>Moyen</th><th>Statut</th><th></th>
            </tr>
          </thead>
          <tbody>
            @for (t of liste.value().content; track t.id) {
              <tr>
                <td>n° {{ t.commandeId }}</td>
                @if (admin) { <td [title]="t.clientId">{{ t.clientId.slice(0, 8) }}</td> }
                <td>{{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ t.montant | number: '1.3-3' }} DT</td>
                <td>{{ methodes[t.methode] }}</td>
                <td><span class="badge">{{ libelles[t.statut] }}</span></td>
                <td><button type="button" (click)="ouvrir(t.id)">Détail</button></td>
              </tr>
            }
          </tbody>
        </table>
        <div class="pages">
          <button type="button" [disabled]="page() === 0" (click)="aller(-1)">Précédent</button>
          <span>Page {{ page() + 1 }} / {{ liste.value().totalPages }}</span>
          <button type="button" [disabled]="page() + 1 >= liste.value().totalPages" (click)="aller(1)">Suivant</button>
        </div>
      } @else {
        <p class="vide">Aucun paiement.</p>
      }
    } @else {
      <p class="chargement">Chargement…</p>
    }

    @if (choisie(); as t) {
      <article class="carte commande">
        <h2>Paiement n° {{ t.id }} — commande n° {{ t.commandeId }}</h2>
        <p>{{ t.montant | number: '1.3-3' }} DT, {{ methodes[t.methode] }}, {{ libelles[t.statut] }}</p>
        @if (admin) { <p>Référence banque : {{ t.referenceExterne }}</p> }
        @if (remboursements.hasValue()) {
          @for (r of remboursements.value(); track r.id) {
            <p>Remboursé {{ r.montant | number: '1.3-3' }} DT le {{ r.date | date: 'dd/MM/yyyy HH:mm' }} : {{ r.motif }}</p>
          }
        }
        @if (admin && reste() > 0) {
          <form (submit)="$event.preventDefault(); rembourser(t.id, +montant.value, motif)">
            <label>Montant (reste {{ reste() | number: '1.3-3' }} DT)
              <input #montant type="number" step="0.001" min="0.001" [max]="reste()" [value]="reste()" required />
            </label>
            <label>Motif <input #motif maxlength="255" required /></label>
            <button type="submit" class="principal" [disabled]="envoi()">Rembourser</button>
          </form>
        }
        <button type="button" (click)="ouvrir(null)">Fermer</button>
      </article>
    }
  `,
})
export class Transactions {
  private readonly http = inject(HttpClient);
  protected readonly admin = inject(Keycloak).hasRealmRole('ADMIN');
  protected readonly methodes = METHODES;
  protected readonly libelles = STATUTS;
  protected readonly statuts = Object.entries(STATUTS);
  protected readonly erreur = signal('');
  protected readonly envoi = signal(false);
  protected readonly page = signal(0);
  private readonly statut = signal('');
  private readonly id = signal<number | null>(null);

  protected readonly liste = httpResource<{ content: Transaction[]; totalPages: number }>(() => ({
    url: '/paiements',
    params: { page: this.page(), size: 10, ...(this.statut() && { statut: this.statut() }) },
  }));
  protected readonly remboursements = httpResource<Remboursement[]>(() =>
    this.id() === null ? undefined : `/paiements/${this.id()}/remboursements`,
  );
  protected readonly choisie = computed(() =>
    this.liste.hasValue() ? this.liste.value().content.find((t) => t.id === this.id()) : undefined,
  );
  protected readonly reste = computed(() => {
    const t = this.choisie();
    return t && this.remboursements.hasValue() ? resteRemboursable(t, this.remboursements.value()) : 0;
  });

  protected filtrer(statut: string) {
    this.statut.set(statut);
    this.page.set(0);
    this.ouvrir(null);
  }

  protected aller(pas: number) {
    this.page.update((p) => p + pas);
    this.ouvrir(null);
  }

  protected ouvrir(id: number | null) {
    this.erreur.set('');
    this.id.set(id);
  }

  protected rembourser(id: number, montant: number, motif: HTMLInputElement) {
    this.erreur.set('');
    this.envoi.set(true); // un double clic ne doit pas rembourser deux fois
    this.http.post(`/paiements/${id}/remboursements`, { montant, motif: motif.value }).subscribe({
      next: () => {
        this.envoi.set(false);
        motif.value = '';
        this.liste.reload();
        this.remboursements.reload();
      },
      error: (e) => {
        this.envoi.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
