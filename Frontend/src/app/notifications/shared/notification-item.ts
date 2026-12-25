import { Component, computed, input, output } from '@angular/core';
import { Notification, TYPES } from '../core/models';
import { dateRelative } from './format';

/** Une notification (utilisée dans la liste et dans le menu de la cloche). */
@Component({
  selector: 'app-notification-item',
  template: `
    <article class="notif" [class.non-lue]="!n().lue" [class.echec]="n().statut === 'ECHEC'"
             [attr.data-famille]="info().famille">
      <span class="notif-icone" aria-hidden="true">{{ info().icone }}</span>
      <div class="notif-corps">
        <div class="notif-entete">
          <strong>{{ n().titre ?? info().libelle }}</strong>
          <span class="notif-date" [title]="n().dateCreation">{{ quand() }}</span>
        </div>
        @if (n().statut === 'ECHEC') {
          <p class="notif-texte">Échec : {{ n().motifEchec }}</p>
        } @else {
          <p class="notif-texte">{{ n().contenu }}</p>
        }
        @if (!compact()) {
          <div class="notif-meta">
            <span class="etiquette">{{ info().libelle }}</span>
            @if (n().commandeId) { <span class="etiquette">Commande n°{{ n().commandeId }}</span> }
            @if (n().lue) { <span class="etiquette lue">Lue</span> }
          </div>
        }
      </div>
      @if (!n().lue && n().statut !== 'ECHEC') {
        <button type="button" class="btn-lien" (click)="lire.emit(n())" title="Marquer comme lue">
          Marquer lue
        </button>
      }
    </article>
  `,
})
export class NotificationItem {
  readonly n = input.required<Notification>();
  readonly compact = input(false);
  readonly lire = output<Notification>();
  protected readonly info = computed(() => TYPES[this.n().type]);
  protected readonly quand = computed(() => dateRelative(this.n().dateCreation));
}
