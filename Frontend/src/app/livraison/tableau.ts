// Tableau de bord de Houssem : nombre de livraisons, tournées et livreurs par statut
import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LIBELLES_STATUT, RESOURCES, Row } from './resources';

@Component({
  selector: 'app-tableau-livraisons',
  imports: [RouterLink],
  template: `
    <h1>Tableau des livraisons</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    @for (s of stats(); track s.key) {
      <article class="carte commande">
        <h2>{{ s.title }} — <a [routerLink]="'/' + s.key">{{ s.total }} au total</a></h2>
        <div class="filtres">
          @for (c of s.counts; track c[0]) {
            <span class="badge" [attr.data-s]="c[0]"><strong>{{ c[1] }}</strong> {{ libelles[c[0]] }}</span>
          }
        </div>
      </article>
    }
  `,
})
export class TableauLivraisons {
  protected readonly stats = signal<{ key: string; title: string; total: number; counts: [string, number][] }[]>([]);
  protected readonly erreur = signal('');
  protected readonly libelles = LIBELLES_STATUT;

  constructor() {
    const http = inject(HttpClient);
    for (const [key, r] of Object.entries(RESOURCES)) {
      http.get<Row[]>(`/api/${key}`).subscribe({
        next: (rows) =>
          this.stats.update((s) => [
            ...s,
            { key, title: r.title, total: rows.length, counts: r.statuses.map((x) => [x, rows.filter((v) => v['statut'] === x).length] as [string, number]) },
          ]),
        error: () => this.erreur.set('Chargement impossible. Vérifiez la gateway et vos droits.'),
      });
    }
  }
}
