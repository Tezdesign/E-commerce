import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';

export interface Barre {
  libelle: string;
  valeur: number;
  couleur?: string;
  sousTitre?: string;
}

/** Liste de barres horizontales qui se remplissent une a une */
@Component({
  selector: 'app-hbars',
  imports: [DecimalPipe],
  template: `
    <ul class="hbars">
      @for (b of barres(); track b.libelle; let i = $index) {
        <li>
          <div class="hb-head">
            <span class="hb-label">{{ b.libelle }} @if (b.sousTitre) { <small>{{ b.sousTitre }}</small> }</span>
            <span class="hb-value">{{ b.valeur | number: format() }}{{ unite() }}</span>
          </div>
          <div class="hb-track">
            <div class="hb-fill" [style.width.%]="(100 * b.valeur) / max()" [style.background]="b.couleur ?? couleur()"
              [style.animation-delay.ms]="150 + i * 90"></div>
          </div>
        </li>
      } @empty {
        <li class="muted small">Pas encore de données.</li>
      }
    </ul>
  `,
})
export class HBars {
  barres = input.required<Barre[]>();
  couleur = input('#1d64a0');
  unite = input('');
  format = input('1.0-0');
  max = computed(() => Math.max(1, ...this.barres().map((b) => b.valeur)));
}
