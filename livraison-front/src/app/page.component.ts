import { Component, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { RESOURCES, Row, Field, Action } from './resources';
import { isAdmin } from './auth';

@Component({ standalone: true, imports: [FormsModule], templateUrl: './page.component.html' })
export class PageComponent {
  private http = inject(HttpClient);
  key: string = inject(ActivatedRoute).snapshot.data['key'];
  res = RESOURCES[this.key]; admin = isAdmin();
  rows = signal<Row[]>([]); error = signal(''); loading = signal(true);
  options: Record<string, { id: any; label: string }[]> = {};
  statut = ''; search = '';
  modal: { title: string; fields: Field[]; values: Row; save: () => void } | null = null;

  constructor() { this.load(); }

  load() {
    this.loading.set(true);
    this.http.get<Row[]>(`/api/${this.key}`, { params: this.statut ? { statut: this.statut } : {} })
      .subscribe({ next: r => { this.rows.set(r); this.loading.set(false); }, error: e => this.fail(e) });
  }
  filtered() {
    const q = this.search.toLowerCase();
    return this.rows().filter(r => this.res.columns.some(c => String(c[1](r)).toLowerCase().includes(q)));
  }
  actions(r: Row) { return this.res.actions.filter(a => a.when.includes(r['statut']) && (!a.admin || this.admin)); }

  private fail(e: HttpErrorResponse) {
    this.loading.set(false);
    this.error.set(e.error?.detail ?? (e.status === 403 ? 'Action réservée à un autre rôle.' : 'Le service ne répond pas.'));
  }
  private send(call: Observable<unknown>) {
    this.error.set('');
    call.subscribe({ next: () => { this.modal = null; this.load(); }, error: e => this.fail(e) });
  }
  private loadOptions(fields: Field[]) {
    for (const f of fields) {
      if (f.options) this.options[f.key] = f.options.map(o => ({ id: o, label: o }));
      if (f.from) this.http.get<Row[]>(`/api/${f.from}`, { params: f.from === 'tournees' ? { statut: 'PLANIFIEE' } : {} })
        .subscribe({ next: r => this.options[f.key] = r.map(x => ({ id: x['id'], label: x['zone'] ? `${x['zone']} (${x['date']})` : `${x['prenom']} ${x['nom']}` })), error: e => this.fail(e) });
    }
  }
  edit(row?: Row) {
    const fields = this.res.fields.filter(f => !row || !f.createOnly);
    const values: Row = row ? { ...row, livreurId: row['livreur']?.id } : {};
    this.error.set(''); this.loadOptions(fields);
    this.modal = { title: `${row ? 'Modifier' : 'Ajouter'} : ${this.res.one}`, fields, values, save: () => {
      const { tournee, livreur, livreurId, ...body } = values;
      this.send(row ? this.http.put('/api/' + this.res.updateUrl(row['id'], values), body)
                    : this.http.post('/api/' + this.res.createUrl(values), body));
    } };
  }
  run(a: Action, r: Row) {
    const values: Row = {};
    const go = () => {
      const query = a.query ?? (a.param ? `${a.param.key}=${encodeURIComponent(values[a.param.key])}` : '');
      this.send(this.http.request(a.method ?? 'post', `/api/${this.key}/${r['id']}/${a.path}?${query}`));
    };
    this.error.set('');
    if (!a.param) return go();
    this.loadOptions([a.param]);
    this.modal = { title: a.label, fields: [a.param], values, save: go };
  }
  remove(r: Row) {
    this.modal = { title: `Supprimer : ${this.res.one} ?`, fields: [], values: {},
      save: () => this.send(this.http.delete('/api/' + this.res.deleteUrl(r['id']))) };
  }
}
