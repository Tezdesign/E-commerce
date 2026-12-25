import { Directive, ElementRef, effect, inject, input } from '@angular/core';

/**
 * Anime un nombre de sa valeur precedente vers la nouvelle (900 ms, ralenti a la fin).
 * Usage : <span [countUp]="montant" [decimales]="3"></span>
 */
@Directive({ selector: '[countUp]' })
export class CountUp {
  countUp = input.required<number>();
  decimales = input(0);

  private el = inject(ElementRef<HTMLElement>);
  private actuel = 0;
  private frame = 0;

  constructor() {
    effect(() => this.animer(Number(this.countUp()) || 0, this.decimales()));
  }

  private animer(cible: number, decimales: number): void {
    cancelAnimationFrame(this.frame);
    const format = new Intl.NumberFormat('fr-FR', {
      minimumFractionDigits: decimales,
      maximumFractionDigits: decimales,
    });
    const reduit = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    const depart = this.actuel;
    const duree = reduit ? 0 : 900;
    const t0 = performance.now();
    const pas = (t: number) => {
      const p = duree ? Math.min(1, (t - t0) / duree) : 1;
      const ease = 1 - Math.pow(1 - p, 3);
      this.actuel = depart + (cible - depart) * ease;
      this.el.nativeElement.textContent = format.format(this.actuel);
      if (p < 1) this.frame = requestAnimationFrame(pas);
    };
    this.frame = requestAnimationFrame(pas);
  }
}
