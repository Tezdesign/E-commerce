// Tableau de bord des paiements (admin) : chiffres repris du front du service Paiement, graphiques en CSS
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { messageErreur } from './catalogue';
import { METHODES, STATUTS, Transaction } from './transactions';

interface Barre {
  nom: string;
  valeur: number;
}

const millimes = (n: number) => Math.round(n * 1000) / 1000;
const jour = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** `partiels` : remboursements des paiements « remboursés en partie » seulement. */
export function resumer(
  paiements: Pick<Transaction, 'montant' | 'statut' | 'methode' | 'dateCreation'>[],
  partiels: { montant: number }[],
  aujourdhui: Date,
) {
  const somme = (l: { montant: number }[]) => millimes(l.reduce((s, x) => s + x.montant, 0));
  // argent réellement reçu un jour, même rendu ensuite
  const recus = paiements.filter((p) => p.statut !== 'EN_ATTENTE' && p.statut !== 'REFUSEE');
  const refuses = paiements.filter((p) => p.statut === 'REFUSEE').length;
  const rembourse = millimes(somme(recus.filter((p) => p.statut === 'REMBOURSEE')) + somme(partiels));
  const compter = (noms: Record<string, string>, cle: 'statut' | 'methode'): Barre[] =>
    Object.entries(noms).map(([k, nom]) => ({ nom, valeur: paiements.filter((p) => p[cle] === k).length }));

  return {
    nombre: paiements.length,
    net: millimes(somme(recus) - rembourse),
    rembourse,
    reussite: recus.length + refuses ? Math.round((100 * recus.length) / (recus.length + refuses)) : null,
    jours: Array.from({ length: 7 }, (_, i) => {
      const d = new Date(aujourdhui.getFullYear(), aujourdhui.getMonth(), aujourdhui.getDate() - 6 + i);
      return { date: d, valeur: somme(recus.filter((p) => p.dateCreation.startsWith(jour(d)))) };
    }),
    statuts: compter(STATUTS, 'statut'),
    methodes: compter(METHODES, 'methode'),
  };
}

@Component({
  selector: 'app-tableau-paiements',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <h1>Tableau de bord des paiements</h1>
    <div class="filtres">
      <button type="button" (click)="charger()">Actualiser</button>
      <a routerLink="/transactions">Voir les transactions</a>
    </div>
    @if (erreur()) {
      <p class="erreur" role="alert">{{ erreur() }}</p>
    } @else if (resume(); as r) {
      <div class="grille">
        <article class="carte"><span>Encaissé net</span><strong class="chiffre">{{ r.net | number: '1.3-3' }} DT</strong></article>
        <article class="carte"><span>Remboursé</span><strong class="chiffre">{{ r.rembourse | number: '1.3-3' }} DT</strong></article>
        <article class="carte"><span>Paiements</span><strong class="chiffre">{{ r.nombre }}</strong></article>
        <article class="carte"><span>Taux de réussite</span><strong class="chiffre">{{ r.reussite === null ? '—' : r.reussite + ' %' }}</strong></article>
      </div>

      <section class="carte graphe">
        <h2>Montants reçus sur 7 jours (DT, avant remboursements)</h2>
        <div class="colonnes">
          @for (j of r.jours; track j.date.getTime()) {
            <div class="colonne" [title]="(j.date | date: 'dd/MM/yyyy') + ' : ' + (j.valeur | number: '1.3-3') + ' DT'">
              <div class="zone">
                @if (j.valeur) { <small>{{ j.valeur | number: '1.0-3' }}</small> }
                <div class="barre" [style.height.%]="hauteur(j.valeur, r.jours)"></div>
              </div>
              <small>{{ j.date | date: 'dd/MM' }}</small>
            </div>
          }
        </div>
      </section>

      @for (g of [{ titre: 'Paiements par statut', barres: r.statuts }, { titre: 'Paiements par moyen', barres: r.methodes }]; track g.titre) {
        <section class="carte graphe">
          <h2>{{ g.titre }}</h2>
          @for (b of g.barres; track b.nom) {
            <div class="ligne" [title]="b.nom + ' : ' + b.valeur">
              <span>{{ b.nom }}</span>
              <div><div class="barre" [style.width.%]="hauteur(b.valeur, g.barres)"></div></div>
              <strong>{{ b.valeur }}</strong>
            </div>
          }
        </section>
      }
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
  styles: `
    .grille { margin-bottom: 1rem; }
    .chiffre { font-size: 1.6rem; }
    .graphe { align-items: stretch; margin-bottom: 1rem; }
    .colonnes { display: flex; gap: 2px; }
    .colonne { flex: 1; text-align: center; }
    .zone { height: 10rem; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; border-bottom: 1px solid var(--trait); }
    .colonne .barre { width: min(2rem, 70%); border-radius: 4px 4px 0 0; }
    .barre { background: var(--terre); }
    .ligne { display: grid; grid-template-columns: 11rem 1fr 3rem; align-items: center; gap: .5rem; padding: .2rem 0; }
    .ligne .barre { height: .75rem; border-radius: 0 4px 4px 0; }
    .ligne strong { text-align: right; }
  `,
})
export class TableauPaiements {
  private readonly http = inject(HttpClient);
  protected readonly erreur = signal('');
  protected readonly resume = signal<ReturnType<typeof resumer> | null>(null);

  constructor() {
    this.charger();
  }

  protected hauteur(valeur: number, serie: { valeur: number }[]) {
    // 85 % au plus : la valeur écrite au-dessus de la colonne doit tenir
    return (85 * valeur) / Math.max(1, ...serie.map((x) => x.valeur));
  }

  protected async charger() {
    this.erreur.set('');
    const page = (n: number) =>
      firstValueFrom(
        this.http.get<{ content: Transaction[]; totalPages: number }>('/paiements', { params: { page: n, size: 100 } }),
      );
    try {
      const premiere = await page(0);
      const tous = [...premiere.content];
      // ponytail: tout est lu puis additionné ici ; une route de statistiques si les paiements se comptent en milliers
      for (let n = 1; n < premiere.totalPages; n++) tous.push(...(await page(n)).content);
      const partiels = await Promise.all(
        tous
          .filter((t) => t.statut === 'REMBOURSEE_PARTIELLEMENT')
          .map((t) => firstValueFrom(this.http.get<{ montant: number }[]>(`/paiements/${t.id}/remboursements`))),
      );
      this.resume.set(resumer(tous, partiels.flat(), new Date()));
    } catch (e) {
      this.erreur.set(messageErreur(e as Parameters<typeof messageErreur>[0]));
    }
  }
}
