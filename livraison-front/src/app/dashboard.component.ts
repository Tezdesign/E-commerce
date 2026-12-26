import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { RESOURCES, Row } from './resources';
@Component({ standalone: true, imports: [RouterLink], template: `
<h1>Tableau de bord</h1>
@if (error()) { <p class="error">{{ error() }}</p> }
@for (s of stats(); track s.key) {
  <section class="card">
    <header><h3>{{ s.title }}</h3><a [routerLink]="'/' + s.key">{{ s.total }} au total</a></header>
    <div class="stats">@for (c of s.counts; track c[0]) { <div [attr.data-s]="c[0]" class="stat"><b>{{ c[1] }}</b>{{ c[0].replace('_', ' ').toLowerCase() }}</div> }</div>
  </section>
}` })
export class DashboardComponent {
  stats = signal<{ key: string; title: string; total: number; counts: [string, number][] }[]>([]);
  error = signal('');
  constructor() {
    const http = inject(HttpClient);
    for (const [key, r] of Object.entries(RESOURCES)) http.get<Row[]>(`/api/${key}`).subscribe({
      next: rows => this.stats.update(s => [...s, { key, title: r.title, total: rows.length, counts: r.statuses.map(x => [x, rows.filter(v => v['statut'] === x).length] as [string, number]) }]),
      error: () => this.error.set('Chargement impossible. Vérifiez la gateway et vos droits.'),
    });
  }
}
