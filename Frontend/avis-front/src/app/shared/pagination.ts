import { Component, input, output } from '@angular/core';
import { Page } from '../core/models';

@Component({
  selector: 'app-pagination',
  template: `
    @if (page().totalPages > 1) {
      <nav class="pagination" aria-label="Pages">
        <button type="button" class="btn secondaire" (click)="aller.emit(page().page - 1)" [disabled]="page().page === 0">Précédent</button>
        <span>Page {{ page().page + 1 }} / {{ page().totalPages }}</span>
        <button type="button" class="btn secondaire" (click)="aller.emit(page().page + 1)" [disabled]="page().page + 1 >= page().totalPages">Suivant</button>
      </nav>
    }
  `,
})
export class Pagination {
  readonly page = input.required<Page<unknown>>();
  readonly aller = output<number>();
}
