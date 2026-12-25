import { Component, ElementRef, HostListener, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EtatService, ToastService } from '../core/etat.service';
import { Notification } from '../core/models';
import { NotificationApi, messageErreur } from '../core/notification-api.service';
import { NotificationItem } from './notification-item';

/** La cloche du bandeau : badge des non lues + aperçu des 5 dernières notifications. */
@Component({
  selector: 'app-cloche',
  imports: [NotificationItem, RouterLink],
  template: `
    <button type="button" class="cloche" (click)="basculer()" [attr.aria-expanded]="ouvert()"
            [attr.aria-label]="etat.nonLues() + ' notification(s) non lue(s)'">
      <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
        <path fill="currentColor" d="M12 22a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 22Zm7-6V11a7 7 0 0 0-5.5-6.84V3.5a1.5 1.5 0 0 0-3 0v.66A7 7 0 0 0 5 11v5l-2 2v1h18v-1l-2-2Z"/>
      </svg>
      @if (etat.nonLues() > 0) {
        <span class="badge">{{ etat.nonLues() > 99 ? '99+' : etat.nonLues() }}</span>
      }
    </button>
    @if (ouvert()) {
      <div class="menu-cloche" role="dialog" aria-label="Dernières notifications">
        <div class="menu-entete">
          <strong>Notifications</strong>
          @if (etat.nonLues() > 0) {
            <button type="button" class="btn-lien" (click)="toutLire()">Tout marquer lu</button>
          }
        </div>
        @if (etat.erreurConnexion()) { <p class="vide">Le service Notifications ne répond pas.</p> }
        @for (n of dernieres(); track n.id) {
          <app-notification-item [n]="n" [compact]="true" (lire)="lire($event)" />
        } @empty {
          <p class="vide">Aucune notification pour le moment.</p>
        }
        <a routerLink="/notifications" class="menu-pied" (click)="ouvert.set(false)">Voir toutes mes notifications</a>
      </div>
    }
  `,
  host: { class: 'cloche-hote notifs' },
})
export class Cloche {
  protected readonly etat = inject(EtatService);
  private readonly api = inject(NotificationApi);
  private readonly toast = inject(ToastService);
  private readonly hote = inject(ElementRef<HTMLElement>);
  protected readonly ouvert = signal(false);
  protected readonly dernieres = signal<Notification[]>([]);

  protected basculer(): void {
    this.ouvert.update((o) => !o);
    if (this.ouvert()) this.charger();
  }

  private charger(): void {
    this.api.mesNotifications(0, 5).subscribe({
      next: (p) => this.dernieres.set(p.content),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected lire(n: Notification): void {
    this.api.lire(n.id).subscribe({
      next: () => { this.charger(); this.etat.rafraichir(); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected toutLire(): void {
    this.api.lireTout().subscribe({
      next: () => { this.charger(); this.etat.rafraichir(); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  /** Ferme le menu quand on clique ailleurs. */
  @HostListener('document:click', ['$event'])
  protected clicDehors(e: MouseEvent): void {
    if (this.ouvert() && !this.hote.nativeElement.contains(e.target as Node)) this.ouvert.set(false);
  }
}
