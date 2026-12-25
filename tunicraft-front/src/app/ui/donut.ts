import { Component, computed, input } from '@angular/core';

export interface Part {
  libelle: string;
  valeur: number;
  couleur: string;
}

/** Graphique en anneau SVG : chaque part se dessine (animation CSS du trait) */
@Component({
  selector: 'app-donut',
  template: `
    <div class="donut-wrap">
      <svg viewBox="0 0 120 120" class="donut">
        <circle cx="60" cy="60" r="46" class="donut-track" />
        @for (a of arcs(); track a.libelle; let i = $index) {
          <circle cx="60" cy="60" r="46" class="donut-arc"
            [attr.stroke]="a.couleur"
            [attr.stroke-dasharray]="a.longueur + ' ' + circonference"
            [attr.stroke-dashoffset]="-a.debut"
            [style.animation-delay.ms]="120 + i * 110">
            <title>{{ a.libelle }} : {{ a.valeur }}</title>
          </circle>
        }
        <text x="60" y="57" class="donut-total">{{ total() }}</text>
        <text x="60" y="73" class="donut-sub">{{ legendeCentre() }}</text>
      </svg>
      <ul class="donut-legend">
        @for (a of parts(); track a.libelle) {
          <li>
            <span class="swatch" [style.background]="a.couleur"></span>
            <span class="lg-label">{{ a.libelle }}</span>
            <span class="lg-value">{{ a.valeur }}</span>
            <span class="lg-pct">{{ total() ? ((100 * a.valeur) / total()).toFixed(0) : 0 }} %</span>
          </li>
        }
      </ul>
    </div>
  `,
})
export class Donut {
  parts = input.required<Part[]>();
  legendeCentre = input('au total');

  readonly circonference = 2 * Math.PI * 46;
  total = computed(() => this.parts().reduce((s, p) => s + p.valeur, 0));
  arcs = computed(() => {
    const total = this.total() || 1;
    let debut = 0;
    const ecart = this.parts().filter((p) => p.valeur > 0).length > 1 ? 2.5 : 0;
    return this.parts()
      .filter((p) => p.valeur > 0)
      .map((p) => {
        const longueur = Math.max(0, (p.valeur / total) * this.circonference - ecart);
        const arc = { ...p, longueur, debut };
        debut += (p.valeur / total) * this.circonference;
        return arc;
      });
  });
}
