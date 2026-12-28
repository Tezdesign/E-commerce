import { HttpClient } from '@angular/common/http';
import { Component, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import Keycloak from 'keycloak-js';
import { catchError, of, switchMap, tap } from 'rxjs';

import { CartesResume, ProduitResume } from './cartes';

/** Sous la fiche produit : produits similaires, et la consultation du client est notée pour « Pour vous ». */
@Component({
  selector: 'app-produits-similaires',
  imports: [CartesResume],
  template: `
    @if (produits().length) {
      <section class="suggestions">
        <h2>Produits similaires</h2>
        <app-cartes-resume [produits]="produits()" />
      </section>
    }
  `,
})
export class ProduitsSimilaires {
  private readonly http = inject(HttpClient);
  private readonly client = !!inject(Keycloak).hasRealmRole('CLIENT');
  readonly produitId = input.required<string>();

  // toObservable : passer d'un produit similaire à un autre garde le même composant
  protected readonly produits = toSignal(
    toObservable(this.produitId).pipe(
      tap((id) => {
        // le service commun en panne ne doit rien casser : erreurs ignorées
        if (this.client) this.http.post('/commun/consultations', { produitId: Number(id) }).subscribe({ error: () => {} });
      }),
      switchMap((id) =>
        this.http.get<ProduitResume[]>(`/commun/recommandations/produits/${encodeURIComponent(id)}`).pipe(catchError(() => of([]))),
      ),
    ),
    { initialValue: [] as ProduitResume[] },
  );
}
