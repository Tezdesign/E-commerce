import { Component, Injectable, inject, signal } from '@angular/core';
import { Icon } from './icon';

export interface Toast {
  id: number;
  type: 'succes' | 'erreur' | 'info';
  titre: string;
  texte?: string;
}

/** Notifications en bas a droite, qui disparaissent seules apres 4,5 s */
@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<Toast[]>([]);
  private compteur = 0;

  succes(titre: string, texte?: string): void {
    this.ajouter({ type: 'succes', titre, texte });
  }

  erreur(titre: string, texte?: string): void {
    this.ajouter({ type: 'erreur', titre, texte });
  }

  info(titre: string, texte?: string): void {
    this.ajouter({ type: 'info', titre, texte });
  }

  fermer(id: number): void {
    this.toasts.update((l) => l.filter((t) => t.id !== id));
  }

  private ajouter(t: Omit<Toast, 'id'>): void {
    const id = ++this.compteur;
    this.toasts.update((l) => [...l.slice(-3), { ...t, id }]);
    setTimeout(() => this.fermer(id), 4500);
  }
}

@Component({
  selector: 'app-toasts',
  imports: [Icon],
  template: `
    <div class="toasts" aria-live="polite">
      @for (t of service.toasts(); track t.id) {
        <div class="toast" [class]="'toast toast-' + t.type">
          <span class="toast-icon">
            <app-icon [name]="t.type === 'succes' ? 'check' : t.type === 'erreur' ? 'alert' : 'info'" [size]="16" [stroke]="2.4" />
          </span>
          <div class="toast-body">
            <div class="toast-title">{{ t.titre }}</div>
            @if (t.texte) {
              <div class="toast-text">{{ t.texte }}</div>
            }
          </div>
          <button class="toast-close" (click)="service.fermer(t.id)" aria-label="Fermer">
            <app-icon name="x" [size]="14" />
          </button>
          <span class="toast-progress"></span>
        </div>
      }
    </div>
  `,
})
export class Toasts {
  protected service = inject(ToastService);
}
