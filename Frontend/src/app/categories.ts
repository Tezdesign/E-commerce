import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';

import { API, Categorie, messageErreur } from './catalogue';

@Component({
  selector: 'app-categories',
  template: `
    <h1>Catégories</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    <p class="succes" role="status">{{ succes() }}</p>

    @for (c of [edition()]; track c) {
      <form #f (submit)="$event.preventDefault(); enregistrer(f)">
        <h2>{{ c ? 'Modifier « ' + c.nom + ' »' : 'Nouvelle catégorie' }}</h2>
        <label>Nom <input name="nom" required maxlength="100" [value]="c?.nom ?? ''" /></label>
        <label>Description <input name="description" maxlength="255" [value]="c?.description ?? ''" /></label>
        <div class="large">
          <button class="principal">{{ c ? 'Enregistrer' : 'Ajouter' }}</button>
          @if (c) { <button type="button" (click)="edition.set(null)">Annuler</button> }
        </div>
      </form>
    }

    <table>
      <thead><tr><th>Nom</th><th>Description</th><th>Actions</th></tr></thead>
      <tbody>
        @if (categories.hasValue()) {
          @for (c of categories.value(); track c.id) {
            <tr>
              <td>{{ c.nom }}</td>
              <td>{{ c.description }}</td>
              <td>
                <button type="button" (click)="edition.set(c)">Modifier</button>
                <button type="button" (click)="supprimer(c)">Supprimer</button>
              </td>
            </tr>
          }
        }
      </tbody>
    </table>
  `,
})
export class Categories {
  private readonly http = inject(HttpClient);
  protected readonly erreur = signal('');
  protected readonly succes = signal('');
  protected readonly edition = signal<Categorie | null>(null);
  protected readonly categories = httpResource<Categorie[]>(() => `${API}/categories`);

  protected enregistrer(form: HTMLFormElement) {
    const corps = Object.fromEntries(new FormData(form));
    const c = this.edition();
    this.envoyer(
      c ? this.http.put(`${API}/categories/${c.id}`, corps) : this.http.post(`${API}/categories`, corps),
      c ? 'Catégorie modifiée.' : 'Catégorie ajoutée.',
      () => {
        this.edition.set(null);
        form.reset();
      },
    );
  }

  protected supprimer(c: Categorie) {
    if (confirm(`Supprimer la catégorie « ${c.nom} » ?`)) {
      this.envoyer(this.http.delete(`${API}/categories/${c.id}`), 'Catégorie supprimée.');
    }
  }

  private envoyer(requete: Observable<unknown>, message: string, apres?: () => void) {
    this.erreur.set('');
    this.succes.set('');
    requete.subscribe({
      next: () => {
        apres?.();
        this.succes.set(message);
        this.categories.reload();
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
