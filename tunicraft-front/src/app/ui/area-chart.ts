import { DecimalPipe } from '@angular/common';
import { Component, computed, input, signal } from '@angular/core';

export interface Serie {
  nom: string;
  couleur: string;
  valeurs: number[];
}

const L = 800;
const H = 260;
const M = { haut: 16, droite: 12, bas: 30, gauche: 52 };

/** Courbe lissee (Catmull-Rom convertie en Bezier) passant par tous les points */
function courbe(points: [number, number][]): string {
  if (!points.length) return '';
  let d = `M${points[0][0]},${points[0][1]}`;
  for (let i = 0; i < points.length - 1; i++) {
    const p0 = points[i - 1] ?? points[i];
    const p1 = points[i];
    const p2 = points[i + 1];
    const p3 = points[i + 2] ?? p2;
    const c1x = p1[0] + (p2[0] - p0[0]) / 6;
    const c1y = Math.min(H - M.bas, p1[1] + (p2[1] - p0[1]) / 6);
    const c2x = p2[0] - (p3[0] - p1[0]) / 6;
    const c2y = Math.min(H - M.bas, p2[1] - (p3[1] - p1[1]) / 6);
    d += ` C${c1x},${c1y} ${c2x},${c2y} ${p2[0]},${p2[1]}`;
  }
  return d;
}

/**
 * Graphique en aires superposees, anime a l'affichage (trace puis remplissage de gauche a droite),
 * avec info-bulle au survol.
 */
@Component({
  selector: 'app-area-chart',
  imports: [DecimalPipe],
  template: `
    <div class="area-chart" (mouseleave)="survol.set(-1)">
      <svg [attr.viewBox]="'0 0 ' + L + ' ' + H" preserveAspectRatio="xMidYMid meet" (mousemove)="bouger($event)">
        <defs>
          @for (s of series(); track s.nom; let i = $index) {
            <linearGradient [attr.id]="'g' + uid + i" x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" [attr.stop-color]="s.couleur" stop-opacity="0.45" />
              <stop offset="100%" [attr.stop-color]="s.couleur" stop-opacity="0.03" />
            </linearGradient>
          }
          <clipPath [attr.id]="'clip' + uid">
            <rect class="reveal-rect" [attr.x]="M.gauche" y="0" [attr.width]="L - M.gauche - M.droite" [attr.height]="H" />
          </clipPath>
        </defs>

        @for (g of grille(); track g.y) {
          <line [attr.x1]="M.gauche" [attr.x2]="L - M.droite" [attr.y1]="g.y" [attr.y2]="g.y" class="grid" />
          <text [attr.x]="M.gauche - 10" [attr.y]="g.y + 4" class="axis y">{{ g.label }}</text>
        }
        @for (e of etiquettesX(); track e.i) {
          <text [attr.x]="e.x" [attr.y]="H - 8" class="axis x">{{ e.label }}</text>
        }

        <g [attr.clip-path]="'url(#clip' + uid + ')'">
          @for (t of traces(); track t.nom; let i = $index) {
            <path [attr.d]="t.aire" [attr.fill]="'url(#g' + uid + i + ')'" />
          }
        </g>
        @for (t of traces(); track t.nom; let i = $index) {
          <path [attr.d]="t.ligne" class="line" [attr.stroke]="t.couleur" pathLength="1" [style.animation-delay.ms]="i * 200" />
        }

        @if (survol() >= 0) {
          <line [attr.x1]="x(survol())" [attr.x2]="x(survol())" [attr.y1]="M.haut" [attr.y2]="H - M.bas" class="cursor" />
          @for (t of traces(); track t.nom) {
            <circle [attr.cx]="x(survol())" [attr.cy]="t.points[survol()][1]" r="5" [attr.fill]="t.couleur" class="dot" />
          }
        }
      </svg>

      @if (survol() >= 0) {
        <div class="chart-tip" [style.left.%]="(100 * x(survol())) / L" [class.left]="survol() > etiquettes().length / 2">
          <div class="tip-title">{{ etiquettes()[survol()] }}</div>
          @for (s of series(); track s.nom) {
            <div class="tip-row">
              <span class="swatch" [style.background]="s.couleur"></span>{{ s.nom }}
              <b>{{ s.valeurs[survol()] | number: '1.0-3' }} {{ unite() }}</b>
            </div>
          }
        </div>
      }

      <div class="chart-legend">
        @for (s of series(); track s.nom) {
          <span><span class="swatch" [style.background]="s.couleur"></span>{{ s.nom }}</span>
        }
      </div>
    </div>
  `,
})
export class AreaChart {
  series = input.required<Serie[]>();
  etiquettes = input.required<string[]>();
  unite = input('');

  protected readonly L = L;
  protected readonly H = H;
  protected readonly M = M;
  protected readonly uid = Math.random().toString(36).slice(2, 8);
  survol = signal(-1);

  private max = computed(() => {
    const m = Math.max(...this.series().flatMap((s) => s.valeurs), 0);
    if (m <= 4) return 4; // petite echelle : graduations entieres 0, 1, 2, 3, 4
    const pas = Math.pow(10, Math.floor(Math.log10(m)));
    return Math.ceil(m / pas) * pas;
  });

  x(i: number): number {
    const n = Math.max(1, this.etiquettes().length - 1);
    return M.gauche + (i * (L - M.gauche - M.droite)) / n;
  }

  private y(v: number): number {
    return M.haut + (1 - v / this.max()) * (H - M.haut - M.bas);
  }

  grille = computed(() =>
    [0, 0.25, 0.5, 0.75, 1].map((f) => {
      const v = this.max() * f;
      return { y: this.y(v), label: v >= 1000 ? (v / 1000).toFixed(v % 1000 ? 1 : 0) + 'k' : String(Math.round(v)) };
    }),
  );

  etiquettesX = computed(() => {
    const e = this.etiquettes();
    const pas = Math.ceil(e.length / 8);
    return e.map((label, i) => ({ i, label, x: this.x(i) })).filter((v) => v.i % pas === 0);
  });

  traces = computed(() =>
    this.series().map((s) => {
      const points = s.valeurs.map((v, i) => [this.x(i), this.y(v)] as [number, number]);
      const ligne = courbe(points);
      const base = H - M.bas;
      const aire = points.length ? `${ligne} L${points[points.length - 1][0]},${base} L${points[0][0]},${base} Z` : '';
      return { nom: s.nom, couleur: s.couleur, points, ligne, aire };
    }),
  );

  bouger(ev: MouseEvent): void {
    const svg = ev.currentTarget as SVGSVGElement;
    const r = svg.getBoundingClientRect();
    const echelle = Math.min(r.width / L, r.height / H);
    const decalage = (r.width - L * echelle) / 2;
    const xv = (ev.clientX - r.left - decalage) / echelle;
    const n = this.etiquettes().length;
    if (!n) return;
    const i = Math.round(((xv - M.gauche) / (L - M.gauche - M.droite)) * (n - 1));
    this.survol.set(Math.max(0, Math.min(n - 1, i)));
  }
}
