import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ToastService } from '../core/etat.service';
import { Notification, Page, StatutNotification, TYPES } from '../core/models';
import { NotificationApi, messageErreur } from '../core/notification-api.service';
import { dateRelative } from '../shared/format';

/** [admin] Toutes les notifications ; relance de celles en échec (POST /{id}/relancer). */
@Component({
  selector: 'app-admin-suivi',
  host: { class: 'notifs' },
  imports: [FormsModule],
  template: `
    <header class="page-entete">
      <div>
        <h1>Suivi des notifications</h1>
        <p class="sous-titre">Une notification passe en <b>échec</b> si son modèle est désactivé ou incomplet.
          Corrigez le modèle, puis relancez-la.</p>
      </div>
    </header>

    <form class="filtres" (ngSubmit)="rechercher(0)">
      <label>Statut
        <select name="statut" [(ngModel)]="statut">
          <option value="">Tous</option>
          <option value="ECHEC">Échec</option>
          <option value="DISPONIBLE">Disponible</option>
          <option value="EN_ATTENTE">En attente</option>
        </select>
      </label>
      <label class="large">Destinataire (identifiant Keycloak)
        <input name="dest" [(ngModel)]="destinataire" placeholder="facultatif" />
      </label>
      <button class="btn" type="submit">Rechercher</button>
    </form>

    @if (page(); as p) {
      <div class="tableau-conteneur">
        <table class="tableau">
          <thead>
            <tr><th>#</th><th>Type</th><th>Destinataire</th><th>Statut</th><th>Contenu / motif</th><th>Créée</th><th></th></tr>
          </thead>
          <tbody>
            @for (n of p.content; track n.id) {
              <tr>
                <td>{{ n.id }}</td>
                <td>{{ types[n.type].icone }} {{ types[n.type].libelle }}</td>
                <td class="mono" [title]="n.destinataireId">{{ n.destinataireId.slice(0, 8) }}…</td>
                <td><span class="statut" [attr.data-statut]="n.statut">{{ n.statut === 'ECHEC' ? 'Échec' : n.statut === 'DISPONIBLE' ? 'Disponible' : 'En attente' }}</span></td>
                <td>{{ n.statut === 'ECHEC' ? n.motifEchec : n.contenu }}</td>
                <td>{{ quand(n.dateCreation) }}</td>
                <td>
                  @if (n.statut === 'ECHEC') {
                    <button type="button" class="btn petit" (click)="relancer(n)">Relancer</button>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="7" class="vide">Aucune notification pour ce filtre.</td></tr>
            }
          </tbody>
        </table>
      </div>
      @if (p.totalPages > 1) {
        <nav class="pagination">
          <button type="button" class="btn secondaire" (click)="rechercher(p.page - 1)" [disabled]="p.page === 0">Précédent</button>
          <span>Page {{ p.page + 1 }} / {{ p.totalPages }} · {{ p.totalElements }} résultat(s)</span>
          <button type="button" class="btn secondaire" (click)="rechercher(p.page + 1)" [disabled]="p.page + 1 >= p.totalPages">Suivant</button>
        </nav>
      }
    }
  `,
})
export class AdminSuivi implements OnInit {
  private readonly api = inject(NotificationApi);
  private readonly toast = inject(ToastService);
  protected readonly types = TYPES;
  protected readonly page = signal<Page<Notification> | null>(null);
  protected statut: StatutNotification | '' = 'ECHEC';
  protected destinataire = '';
  protected readonly quand = dateRelative;

  ngOnInit(): void {
    this.rechercher(0);
  }

  protected rechercher(numero: number): void {
    this.api.rechercher(numero, 10, this.statut || undefined, this.destinataire.trim() || undefined).subscribe({
      next: (p) => this.page.set(p),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected relancer(n: Notification): void {
    this.api.relancer(n.id).subscribe({
      next: () => { this.toast.succes(`Notification #${n.id} relancée : elle est maintenant disponible`); this.rechercher(this.page()?.page ?? 0); },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
