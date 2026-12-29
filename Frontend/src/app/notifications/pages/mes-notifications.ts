import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EtatService, ToastService } from '../core/etat.service';
import { Notification, Page } from '../core/models';
import { NotificationApi, messageErreur } from '../core/notification-api.service';
import { NotificationItem } from '../shared/notification-item';

type Filtre = 'toutes' | 'non-lues' | 'lues';

/** Écran principal : les notifications de l'utilisateur connecté (GET /api/notifications/me). */
@Component({
  selector: 'app-mes-notifications',
  host: { class: 'notifs' },
  imports: [NotificationItem],
  template: `
    <header class="page-entete">
      <div>
        <h1>Mes notifications</h1>
        <p class="sous-titre">Suivi de vos commandes et livraisons, mis à jour automatiquement.</p>
      </div>
      <button type="button" class="btn" (click)="toutLire()" [disabled]="etat.nonLues() === 0">
        Tout marquer comme lu
      </button>
    </header>

    @if (suggestions() !== null) {
      <label class="case">
        <input type="checkbox" id="pref-suggestions" [checked]="suggestions()" [disabled]="enregistrement()"
               (change)="changerSuggestions($event)" />
        <span>Recevoir des suggestions de produits</span>
      </label>
    }

    <div class="onglets" role="tablist">
      @for (f of filtres; track f.valeur) {
        <button type="button" role="tab" [class.actif]="filtre() === f.valeur"
                [attr.aria-selected]="filtre() === f.valeur" (click)="changerFiltre(f.valeur)">
          {{ f.libelle }}
          @if (f.valeur === 'non-lues' && etat.nonLues() > 0) { <span class="pastille">{{ etat.nonLues() }}</span> }
        </button>
      }
    </div>

    @if (chargement()) {
      <p class="chargement">Chargement…</p>
    } @else if (page(); as p) {
      <div class="liste">
        @for (n of p.content; track n.id) {
          <app-notification-item [n]="n" (lire)="lire($event)" />
        } @empty {
          <div class="vide grand">
            <p><strong>Aucune notification{{ filtre() === 'non-lues' ? ' non lue' : '' }}.</strong></p>
            <p>Vous serez prévenu ici dès qu'une commande ou une livraison évolue.</p>
          </div>
        }
      </div>
      @if (p.totalPages > 1) {
        <nav class="pagination" aria-label="Pages">
          <button type="button" class="btn secondaire" (click)="aller(p.page - 1)" [disabled]="p.page === 0">Précédent</button>
          <span>Page {{ p.page + 1 }} / {{ p.totalPages }} · {{ p.totalElements }} notification(s)</span>
          <button type="button" class="btn secondaire" (click)="aller(p.page + 1)" [disabled]="p.page + 1 >= p.totalPages">Suivant</button>
        </nav>
      }
    }
  `,
})
export class MesNotifications implements OnInit {
  private readonly api = inject(NotificationApi);
  private readonly toast = inject(ToastService);
  protected readonly etat = inject(EtatService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly filtres: { valeur: Filtre; libelle: string }[] = [
    { valeur: 'toutes', libelle: 'Toutes' },
    { valeur: 'non-lues', libelle: 'Non lues' },
    { valeur: 'lues', libelle: 'Lues' },
  ];
  protected readonly filtre = signal<Filtre>('toutes');
  protected readonly page = signal<Page<Notification> | null>(null);
  protected readonly chargement = signal(true);
  /** null tant que la préférence n'est pas chargée. */
  protected readonly suggestions = signal<boolean | null>(null);
  protected readonly enregistrement = signal(false);
  private numero = 0;

  ngOnInit(): void {
    this.charger();
    this.api.preferences().subscribe({
      next: (p) => this.suggestions.set(p.suggestions),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
    // Une nouvelle notification est arrivée (compteur en hausse) : on recharge la liste.
    this.etat.nouvelles.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.charger(false));
  }

  protected changerFiltre(f: Filtre): void {
    this.filtre.set(f);
    this.numero = 0;
    this.charger();
  }

  protected aller(numero: number): void {
    this.numero = numero;
    this.charger();
  }

  private charger(afficherChargement = true): void {
    if (afficherChargement) this.chargement.set(true);
    const lue = this.filtre() === 'toutes' ? undefined : this.filtre() === 'lues';
    this.api.mesNotifications(this.numero, 10, lue).subscribe({
      next: (p) => { this.page.set(p); this.chargement.set(false); },
      error: (e) => { this.chargement.set(false); this.toast.erreur(messageErreur(e)); },
    });
  }

  protected lire(n: Notification): void {
    this.api.lire(n.id).subscribe({
      next: () => { this.charger(false); this.etat.rafraichir(); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected changerSuggestions(evenement: Event): void {
    const caseACocher = evenement.target as HTMLInputElement;
    const suggestions = caseACocher.checked;
    this.enregistrement.set(true);
    this.api.changerPreferences({ suggestions }).subscribe({
      next: () => {
        this.enregistrement.set(false);
        this.suggestions.set(suggestions);
        this.toast.succes(suggestions ? 'Suggestions activées' : 'Vous ne recevrez plus de suggestions');
      },
      error: (e) => {
        this.enregistrement.set(false);
        caseACocher.checked = !suggestions; // le choix n'a pas été enregistré
        this.toast.erreur(messageErreur(e));
      },
    });
  }

  protected toutLire(): void {
    this.api.lireTout().subscribe({
      next: (r) => {
        this.toast.succes(`${r.misesAJour} notification(s) marquée(s) comme lue(s)`);
        this.charger(false);
        this.etat.rafraichir();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
