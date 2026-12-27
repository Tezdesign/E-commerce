import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Avis, STATUTS } from '../core/models';
import { Etoiles } from './etoiles';
import { dateRelative } from './format';

/** Un avis. Les boutons propres à chaque écran sont fournis par le parent (ng-content). */
@Component({
  selector: 'app-avis-carte',
  imports: [Etoiles, RouterLink],
  template: `
    <article class="carte avis" [class.a-moi]="avis().deMoi && !afficherStatut()">
      <div class="entete">
        <span class="initiale" aria-hidden="true">{{ avis().auteur.charAt(0).toUpperCase() }}</span>
        <div class="qui">
          <strong>{{ avis().auteur }}</strong>
          @if (avis().deMoi) { <span class="etiquette moi">Votre avis</span> }
          <small>
            <span [title]="avis().dateCreation">{{ quand(avis().dateCreation) }}</span>
            @if (avis().dateModification) { · modifié }
            · <span title="Achat vérifié auprès du service Commandes">achat vérifié</span>
          </small>
        </div>
        @if (afficherStatut()) {
          <span class="statut" [attr.data-statut]="avis().statut">{{ statuts[avis().statut] }}</span>
        }
        <app-etoiles [note]="avis().note" />
      </div>
      @if (afficherProduit()) {
        <h3><a [routerLink]="['/produits', avis().produitId]">{{ avis().produitNom ?? 'Produit n°' + avis().produitId }}</a></h3>
      }
      @if (avis().titre) { <h3>{{ avis().titre }}</h3> }
      <p>{{ avis().commentaire }}</p>
      <div class="pied"><ng-content select="button" /></div>
      <ng-content />
    </article>
  `,
})
export class AvisCarte {
  readonly avis = input.required<Avis>();
  readonly afficherProduit = input(false);
  readonly afficherStatut = input(false);
  protected readonly statuts = STATUTS;
  protected readonly quand = dateRelative;
}
