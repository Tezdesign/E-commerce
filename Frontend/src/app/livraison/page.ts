// Page liste (livraisons, tournées, livreurs), reprise du front de Houssem avec notre connexion et notre style
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import Keycloak from 'keycloak-js';
import { Observable } from 'rxjs';

import { messageErreur } from '../catalogue';
import { LIBELLES_STATUT, Action, Field, RESOURCES, Row } from './resources';

interface Modale {
  title: string;
  fields: Field[];
  values: Row;
  save: () => void;
}

@Component({
  selector: 'app-page-livraison',
  imports: [FormsModule],
  templateUrl: './page.html',
})
export class PageLivraison {
  private readonly http = inject(HttpClient);
  protected readonly key: string = inject(ActivatedRoute).snapshot.data['key'];
  protected readonly res = RESOURCES[this.key];
  protected readonly admin = inject(Keycloak).hasRealmRole('ADMIN');
  private readonly compte = String(inject(Keycloak).tokenParsed?.['preferred_username'] ?? '').toLowerCase();
  protected readonly rows = signal<Row[]>([]);
  protected readonly erreur = signal('');
  protected readonly chargement = signal(true);
  // signaux : l'application est sans zone.js, les réponses doivent rafraîchir l'écran
  protected readonly options = signal<Record<string, { id: unknown; label: string }[]>>({});
  protected readonly modale = signal<Modale | null>(null);
  protected readonly libelles = LIBELLES_STATUT;
  protected statut = '';
  protected recherche = '';

  constructor() {
    this.charger();
  }

  protected charger() {
    this.chargement.set(true);
    this.http.get<Row[]>(`/api/${this.key}`, { params: this.statut ? { statut: this.statut } : {} }).subscribe({
      next: (r) => {
        this.rows.set(r);
        this.chargement.set(false);
      },
      error: (e) => this.echec(e),
    });
  }

  protected filtrees() {
    const q = this.recherche.toLowerCase();
    return this.rows().filter((r) => this.res.columns.some((c) => String(c[1](r)).toLowerCase().includes(q)));
  }

  protected actions(r: Row) {
    // un livreur n'agit que sur sa fiche, ses tournées et ses livraisons (le service le vérifie aussi)
    const proprietaire = r['compte'] ?? r['livreur']?.compte ?? r['tournee']?.livreur?.compte;
    const aMoi = !!proprietaire && String(proprietaire).toLowerCase() === this.compte;
    return this.res.actions.filter((a) => a.when.includes(r['statut']) && (this.admin || (!a.admin && aMoi)));
  }

  protected modifier(row?: Row) {
    const fields = this.res.fields.filter((f) => !row || !f.createOnly);
    const values: Row = row ? { ...row, livreurId: row['livreur']?.id } : {};
    this.erreur.set('');
    this.chargerOptions(fields);
    this.modale.set({
      title: `${row ? 'Modifier' : 'Ajouter'} : ${this.res.one}`,
      fields,
      values,
      save: () => {
        const { tournee, livreur, livreurId, ...body } = values;
        this.envoyer(
          row
            ? this.http.put('/api/' + this.res.updateUrl(row['id'], values), body)
            : this.http.post('/api/' + this.res.createUrl!(values), body),
        );
      },
    });
  }

  protected lancer(a: Action, r: Row) {
    const values: Row = {};
    const go = () => {
      const query = a.query ?? (a.param ? `${a.param.key}=${encodeURIComponent(values[a.param.key])}` : '');
      this.envoyer(this.http.request(a.method ?? 'post', `/api/${this.key}/${r['id']}/${a.path}?${query}`));
    };
    this.erreur.set('');
    if (!a.param) return go();
    this.chargerOptions([a.param]);
    this.modale.set({ title: a.label, fields: [a.param], values, save: go });
  }

  protected supprimer(r: Row) {
    this.erreur.set('');
    this.modale.set({
      title: `Supprimer : ${this.res.one} ?`,
      fields: [],
      values: {},
      save: () => this.envoyer(this.http.delete('/api/' + this.res.deleteUrl(r['id']))),
    });
  }

  private echec(e: HttpErrorResponse) {
    this.chargement.set(false);
    this.erreur.set(e.status === 403 ? 'Action réservée à un autre rôle.' : messageErreur(e));
  }

  private envoyer(appel: Observable<unknown>) {
    this.erreur.set('');
    appel.subscribe({
      next: () => {
        this.modale.set(null);
        this.charger();
      },
      error: (e) => this.echec(e),
    });
  }

  private chargerOptions(fields: Field[]) {
    const poser = (key: string, liste: { id: unknown; label: string }[]) => this.options.update((o) => ({ ...o, [key]: liste }));
    for (const f of fields) {
      if (f.options) poser(f.key, f.options.map((o) => ({ id: o, label: LIBELLES_STATUT[o] ?? o })));
      if (f.from) {
        this.http.get<Row[]>(`/api/${f.from}`, { params: f.from === 'tournees' ? { statut: 'PLANIFIEE' } : {} }).subscribe({
          next: (r) =>
            poser(f.key, r.map((x) => ({ id: x['id'], label: x['zone'] ? `${x['zone']} (${x['date']})` : `${x['prenom']} ${x['nom']}` }))),
          error: (e) => this.echec(e),
        });
      }
    }
  }
}
