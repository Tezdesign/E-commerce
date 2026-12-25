import { Component, computed, input } from '@angular/core';
import { LIBELLES_STATUT, StatutTransaction } from '../core/models';

@Component({
  selector: 'app-statut',
  template: `<span class="badge" [class]="'badge s-' + statut()">{{ libelle() }}</span>`,
})
export class StatutBadge {
  statut = input.required<StatutTransaction>();
  libelle = computed(() => LIBELLES_STATUT[this.statut()] ?? this.statut());
}
