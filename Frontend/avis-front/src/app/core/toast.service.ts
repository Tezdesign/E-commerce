import { Injectable, signal } from '@angular/core';

/** Petits messages en bas de l'écran (succès / erreur). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly message = signal<{ texte: string; erreur: boolean } | null>(null);
  private minuteur?: ReturnType<typeof setTimeout>;

  succes(texte: string): void {
    this.afficher(texte, false, 4000);
  }

  erreur(texte: string): void {
    this.afficher(texte, true, 7000);
  }

  private afficher(texte: string, erreur: boolean, duree: number): void {
    clearTimeout(this.minuteur);
    this.message.set({ texte, erreur });
    this.minuteur = setTimeout(() => this.message.set(null), duree);
  }
}
