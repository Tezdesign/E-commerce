// Transactions, détail et remboursement : logique reprise du front du service Paiement
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, effect, ElementRef, inject, signal, viewChild, WritableSignal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';
import { lireNoms } from './noms';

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

export interface Facture {
  id: number;
  numero: string;
  transactionId: number;
  commandeId: string;
  clientId: string;
  montantHT: number;
  tva: number;
  montantTTC: number;
  dateEmission: string;
}

export const COULEURS: Record<string, string> = {
  REUSSIE: '#2f7d4f',
  EN_ATTENTE: '#d99a1e',
  REFUSEE: '#b3261e',
  REMBOURSEE_PARTIELLEMENT: '#1f5f8b',
  REMBOURSEE: '#7a5bb5',
};

/** L'API pagine : on lit toutes les pages pour les totaux. */
export async function toutLire(http: HttpClient) {
  const page = (n: number) =>
    firstValueFrom(
      http.get<{ content: Transaction[]; totalPages: number }>('/paiements', { params: { page: n, size: 100 } }),
    );
  const premiere = await page(0);
  const tous = [...premiere.content];
  // ponytail: tout est lu puis additionné ici ; une route de statistiques si les paiements se comptent en milliers
  for (let n = 1; n < premiere.totalPages; n++) tous.push(...(await page(n)).content);
  return tous;
}

/** PDF du service : passe par HttpClient, un simple lien n'enverrait pas le jeton. */
export async function telechargerPdf(http: HttpClient, f: Facture) {
  const pdf = await firstValueFrom(http.get(`/factures/${f.id}/pdf`, { responseType: 'blob' }));
  const lien = document.createElement('a');
  lien.href = URL.createObjectURL(pdf);
  lien.download = `${f.numero}.pdf`;
  lien.click();
  URL.revokeObjectURL(lien.href);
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
    <div class="cases">
      @for (c of cases(); track c.statut) {
        <button type="button" class="case" [class.choisie]="statut() === c.statut" [attr.aria-pressed]="statut() === c.statut"
          (click)="filtrer(statut() === c.statut ? '' : c.statut)">
          <span><i class="point" [style.background]="couleurs[c.statut]"></i>{{ libelles[c.statut] }}</span>
          <strong>{{ c.nombre }}</strong>
          <small>{{ c.montant | number: '1.3-3' }} DT</small>
        </button>
      }
    </div>
    <div class="filtres">
      <input type="search" inputmode="numeric" placeholder="Numéro de commande" aria-label="Numéro de commande"
        [value]="commande()" (input)="chercher(commande, $any($event.target).value)" />
      @if (admin) {
        <select aria-label="Client" (change)="chercher(client, $any($event.target).value)">
          <option value="" [selected]="!client()">Tous les clients</option>
          @for (c of clients(); track c) { <option [value]="c" [selected]="client() === c">{{ noms.client(c) }}</option> }
        </select>
      }
      @if (commande() || client() || statut()) { <button type="button" (click)="effacer()">Effacer</button> }
      <button type="button" (click)="actualiser()">Actualiser</button>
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
                <td>{{ noms.commande(t.commandeId) }} <small>n° {{ t.commandeId }}</small></td>
                @if (admin) { <td>{{ noms.client(t.clientId) }}</td> }
                <td>{{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ t.montant | number: '1.3-3' }} DT</td>
                <td>{{ methodes[t.methode] }}</td>
                <td><span class="badge"><i class="point" [style.background]="couleurs[t.statut]"></i>{{ libelles[t.statut] }}</span></td>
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
        <p class="vide">{{ commande() || client() || statut() ? 'Aucun paiement ne correspond.' : 'Aucun paiement.' }}</p>
      }
    } @else {
      <p class="chargement">Chargement…</p>
    }

    @if (choisie(); as t) {
      <article class="carte commande detail-paiement" #fiche>
        <h2>{{ noms.commande(t.commandeId) }}</h2>
        <p>Paiement n° {{ t.id }}, commande n° {{ t.commandeId }}@if (admin) {, {{ noms.client(t.clientId) }}}</p>
        <p>{{ t.montant | number: '1.3-3' }} DT, {{ methodes[t.methode] }}, {{ libelles[t.statut] }}</p>
        @if (admin) { <p>Référence banque : {{ t.referenceExterne }}</p> }
        @if (rembourse() > 0) {
          <label class="large">Remboursé {{ rembourse() | number: '1.3-3' }} sur {{ t.montant | number: '1.3-3' }} DT
            <progress [value]="rembourse()" [max]="t.montant"></progress>
          </label>
        }
        <ol class="frise">
          <li>
            {{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }} : paiement
            {{ t.statut === 'REFUSEE' ? 'refusé' : t.statut === 'EN_ATTENTE' ? 'en attente' : 'reçu' }}
          </li>
          @if (remboursements.hasValue()) {
            @for (r of remboursements.value(); track r.id) {
              <li>{{ r.date | date: 'dd/MM/yyyy HH:mm' }} : {{ r.montant | number: '1.3-3' }} DT remboursés, {{ r.motif }}</li>
            }
          }
        </ol>
        @if (facture(); as f) {
          <p>
            Facture <strong>{{ f.numero }}</strong> : HT {{ f.montantHT | number: '1.3-3' }}, TVA {{ f.tva | number: '1.3-3' }},
            TTC {{ f.montantTTC | number: '1.3-3' }} DT
          </p>
          <button type="button" (click)="pdf(f)">Télécharger la facture</button>
        }
        @if (admin && reste() > 0) {
          <form (submit)="$event.preventDefault(); rembourser(t.id, +montant.value, motif)">
            <label>Montant (reste {{ reste() | number: '1.3-3' }} DT)
              <input #montant type="number" step="0.001" min="0.001" [max]="reste()" [value]="reste()" required />
            </label>
            <div class="filtres large">
              <button type="button" (click)="montant.value = '' + reste()">Totalité</button>
              <button type="button" (click)="montant.value = '' + moitie()">Moitié</button>
            </div>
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
  protected readonly noms = lireNoms();
  protected readonly couleurs = COULEURS;
  protected readonly erreur = signal('');
  protected readonly envoi = signal(false);
  protected readonly page = signal(0);
  protected readonly statut = signal('');
  protected readonly commande = signal('');
  protected readonly client = signal('');
  // « ?paiement=12 » : la page des factures mène directement à la fiche
  private readonly id = signal<number | null>(
    Number(inject(ActivatedRoute).snapshot.queryParamMap.get('paiement')) || null,
  );
  private readonly tous = signal<Transaction[]>([]);
  protected readonly cases = computed(() =>
    (Object.keys(STATUTS) as (keyof typeof STATUTS)[]).map((statut) => {
      const l = this.tous().filter((t) => t.statut === statut);
      return { statut, nombre: l.length, montant: l.reduce((s, t) => s + t.montant, 0) };
    }),
  );
  protected readonly clients = computed(() => [...new Set(this.tous().map((t) => t.clientId))]);

  protected readonly liste = httpResource<{ content: Transaction[]; totalPages: number }>(() => ({
    url: '/paiements',
    params: {
      page: this.page(),
      size: 10,
      ...(this.statut() && { statut: this.statut() }),
      ...(this.commande().trim() && { commandeId: this.commande().trim() }),
      ...(this.client().trim() && { clientId: this.client().trim() }),
    },
  }));
  protected readonly remboursements = httpResource<Remboursement[]>(() =>
    this.id() === null ? undefined : `/paiements/${this.id()}/remboursements`,
  );
  private readonly detail = httpResource<Transaction>(() => (this.id() === null ? undefined : `/paiements/${this.id()}`));
  protected readonly choisie = computed(() =>
    this.id() !== null && this.detail.hasValue() ? this.detail.value() : undefined,
  );
  private readonly factures = httpResource<Facture[]>(() => {
    const t = this.choisie();
    return t ? { url: '/factures', params: { clientId: t.clientId } } : undefined;
  });
  protected readonly facture = computed(() =>
    this.factures.hasValue() ? this.factures.value().find((f) => f.transactionId === this.choisie()?.id) : undefined,
  );
  protected readonly rembourse = computed(() =>
    this.remboursements.hasValue() ? this.remboursements.value().reduce((s, r) => s + r.montant, 0) : 0,
  );
  protected readonly moitie = computed(() => Math.round(this.reste() * 500) / 1000);
  private readonly fiche = viewChild<ElementRef<HTMLElement>>('fiche');

  constructor() {
    this.compter();
    effect(() => this.fiche()?.nativeElement.scrollIntoView?.({ block: 'nearest' }));
  }

  private async compter() {
    try {
      this.tous.set(await toutLire(this.http));
    } catch {
      // la liste affiche déjà que le service est indisponible
    }
  }

  protected actualiser() {
    this.noms.recharger();
    this.liste.reload();
    this.detail.reload();
    this.compter();
  }

  protected chercher(champ: WritableSignal<string>, valeur: string) {
    champ.set(valeur);
    this.page.set(0);
    this.ouvrir(null);
  }

  protected effacer() {
    this.commande.set('');
    this.client.set('');
    this.filtrer('');
  }

  protected pdf(f: Facture) {
    this.erreur.set('');
    telechargerPdf(this.http, f).catch((e) => this.erreur.set(messageErreur(e)));
  }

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
        this.actualiser();
        this.remboursements.reload();
        this.factures.reload();
      },
      error: (e) => {
        this.envoi.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
