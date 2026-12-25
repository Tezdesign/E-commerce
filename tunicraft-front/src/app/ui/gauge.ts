import { Component, computed, input } from '@angular/core';

/** Jauge demi-cercle animee (aiguille + arc), valeur de 0 a 100 */
@Component({
  selector: 'app-gauge',
  template: `
    <div class="gauge">
      <svg viewBox="0 0 200 120">
        <path d="M20 105 A80 80 0 0 1 180 105" class="gauge-track" pathLength="100" />
        <path d="M20 105 A80 80 0 0 1 180 105" class="gauge-value" pathLength="100"
          [style.stroke]="couleur()" [style.stroke-dasharray]="valeurBornee() + ' 100'" />
        <g class="gauge-needle" [style.transform]="'rotate(' + angle() + 'deg)'">
          <path d="M100 105 L96 104 L100 38 L104 104 Z" />
          <circle cx="100" cy="105" r="7" />
        </g>
      </svg>
      <div class="gauge-value-text" [style.color]="couleur()">{{ valeurBornee().toFixed(0) }}<small>%</small></div>
      <div class="gauge-label">{{ libelle() }}</div>
      <div class="gauge-scale"><span>0 %</span><span>100 %</span></div>
    </div>
  `,
})
export class Gauge {
  valeur = input.required<number>();
  libelle = input('');

  valeurBornee = computed(() => Math.max(0, Math.min(100, this.valeur() || 0)));
  angle = computed(() => -90 + (this.valeurBornee() * 180) / 100);
  couleur = computed(() => (this.valeurBornee() >= 75 ? '#1f9d6a' : this.valeurBornee() >= 50 ? '#d4931f' : '#d9534f'));
}
