import { Component, computed, input } from '@angular/core';
import { noteTexte } from './format';

/** Affiche une note de 0 à 5, avec étoiles partielles (4,3 -> quatre étoiles et un tiers). */
@Component({
  selector: 'app-etoiles',
  template: `
    <span class="etoiles" [class.grandes]="grandes()" role="img" [attr.aria-label]="libelle()">
      ★★★★★<span class="pleines" aria-hidden="true" [style.width.%]="(note() ?? 0) * 20">★★★★★</span>
    </span>
  `,
})
export class Etoiles {
  readonly note = input.required<number | null>();
  readonly grandes = input(false);
  protected readonly libelle = computed(() =>
    this.note() === null ? 'Pas encore de note' : `Note : ${noteTexte(this.note())} sur 5`);
}
