import { Component, input, signal } from '@angular/core';
import { Icon } from './icon';

/**
 * Panneau d'administration : titre, sous-titre, actions, contenu repliable (animation de hauteur).
 * Usage : <app-panel titre="Ventes" sousTitre="7 jours"> ... </app-panel>
 */
@Component({
  selector: 'app-panel',
  imports: [Icon],
  host: { class: 'panel reveal', '[style.animation-delay.ms]': 'delai()', '[class.panel-closed]': 'ferme()' },
  template: `
    <header class="panel-head">
      <div class="panel-title">
        @if (icone()) {
          <span class="panel-icon"><app-icon [name]="icone()" [size]="16" /></span>
        }
        <h2>{{ titre() }}</h2>
        @if (sousTitre()) {
          <small>{{ sousTitre() }}</small>
        }
      </div>
      <div class="panel-tools">
        <ng-content select="[panel-actions]" />
        @if (repliable()) {
          <button class="tool" (click)="ferme.set(!ferme())" [attr.aria-label]="ferme() ? 'Déplier' : 'Replier'">
            <app-icon name="chevron" [size]="14" [class.rot-up]="!ferme()" [class.rot-down]="ferme()" />
          </button>
        }
      </div>
    </header>
    <div class="panel-body-wrap">
      <div class="panel-body" [class.flush]="flush()">
        <ng-content />
      </div>
    </div>
  `,
})
export class Panel {
  titre = input.required<string>();
  sousTitre = input('');
  icone = input('');
  delai = input(0);
  repliable = input(true);
  /** Contenu colle aux bords (tableaux) */
  flush = input(false);
  ferme = signal(false);
}
