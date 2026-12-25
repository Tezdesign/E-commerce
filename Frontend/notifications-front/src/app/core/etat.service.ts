import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, switchMap, timer } from 'rxjs';
import { CONFIG } from '../config';
import { NotificationApi } from './notification-api.service';

/**
 * Compteur de la cloche, partagé par tous les écrans.
 * Rafraîchi toutes les 10 s, et aussitôt après une action (lecture, simulation...).
 * Émet "nouvelles" quand le compteur augmente, pour que la liste se recharge seule.
 */
@Injectable({ providedIn: 'root' })
export class EtatService {
  private readonly api = inject(NotificationApi);
  readonly nonLues = signal(0);
  readonly erreurConnexion = signal(false);
  readonly nouvelles = new Subject<void>();
  private readonly demande = new Subject<void>();

  constructor() {
    const destroyRef = inject(DestroyRef);
    timer(0, CONFIG.rafraichissementMs)
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe(() => this.demande.next());
    this.demande
      .pipe(switchMap(() => this.api.compterNonLues()), takeUntilDestroyed(destroyRef))
      .subscribe({ next: (r) => this.maj(r.nonLues), error: () => this.erreurConnexion.set(true) });
  }

  rafraichir(): void {
    this.demande.next();
  }

  private maj(n: number): void {
    this.erreurConnexion.set(false);
    const avant = this.nonLues();
    this.nonLues.set(n);
    if (n > avant) this.nouvelles.next();
  }
}

/** Petits messages en bas de l'écran (succès / erreur). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly message = signal<{ texte: string; erreur: boolean } | null>(null);
  private minuteur?: ReturnType<typeof setTimeout>;

  succes(texte: string): void {
    this.afficher(texte, false);
  }

  erreur(texte: string): void {
    this.afficher(texte, true);
  }

  private afficher(texte: string, erreur: boolean): void {
    clearTimeout(this.minuteur);
    this.message.set({ texte, erreur });
    this.minuteur = setTimeout(() => this.message.set(null), 4000);
  }
}
