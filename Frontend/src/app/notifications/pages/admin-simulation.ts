import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../core/auth.service';
import { EtatService, ToastService } from '../core/etat.service';
import { LISTE_TYPES, SimulationResponse, TYPES, TypeNotification } from '../core/models';
import { NotificationApi, messageErreur } from '../core/notification-api.service';

/**
 * [admin] Démonstration : publie un événement comme le feraient les autres services.
 * Avec RabbitMQ, l'événement passe par l'exchange "ecommerce.events" puis est consommé
 * de façon asynchrone ; la cloche du destinataire s'allume quelques secondes plus tard.
 */
@Component({
  selector: 'app-admin-simulation',
  host: { class: 'notifs' },
  imports: [FormsModule],
  template: `
    <header class="page-entete">
      <div>
        <h1>Simuler un événement</h1>
        <p class="sous-titre">Remplace les autres services (Commandes, Livraison, Intelligence) pendant la démonstration :
          l'événement est publié dans RabbitMQ, puis transformé en notification.</p>
      </div>
    </header>

    <div class="deux-colonnes">
      <form class="carte formulaire" (ngSubmit)="publier()">
        <label>Type d'événement
          <select name="type" [(ngModel)]="type">
            @for (t of listeTypes; track t) {
              <option [value]="t">{{ types[t].icone }} {{ types[t].libelle }} ({{ t }})</option>
            }
          </select>
        </label>
        <label>Destinataire (identifiant Keycloak « sub »)
          <input name="dest" [(ngModel)]="destinataire" required />
          <small>Par défaut : vous-même ({{ auth.username }}). Pour un autre compte, copiez son identifiant
            affiché dans son menu utilisateur.</small>
        </label>
        @if (estSuggestion()) {
          <label>Produits suggérés (séparés par des virgules)
            <input name="produits" [(ngModel)]="produits" />
            <small>Si le destinataire a refusé les suggestions, il ne recevra rien : c'est voulu.</small>
          </label>
        } @else {
        <div class="ligne">
          <label>N° de commande (commandeId)
            <input name="cmd" type="number" [(ngModel)]="commandeId" />
          </label>
          @if (estCommande()) {
            <label>numeroCommande
              <input name="num" [(ngModel)]="numeroCommande" />
            </label>
          } @else {
            <label>codeSuivi
              <input name="suivi" [(ngModel)]="codeSuivi" />
            </label>
          }
        </div>
        }
        <div class="actions">
          <button class="btn" type="submit" [disabled]="envoi()">Publier l'événement</button>
        </div>
      </form>

      <aside class="carte">
        <h2>Ce qui va se passer</h2>
        <ol class="etapes">
          <li>Publication sur l'exchange <code>{{ estSuggestion() ? 'commun.events' : 'ecommerce.events' }}</code>, clé <code>{{ cle() }}</code></li>
          <li>La file <code>{{ estSuggestion() ? 'notification.groupe' : 'notification.evenements' }}</code> reçoit le message</li>
          <li>Le service applique le modèle <code>{{ type }}</code></li>
          <li>La cloche du destinataire s'allume (≤ 10 s)</li>
        </ol>
        @if (resultats().length > 0) {
          <h2>Derniers envois</h2>
          <ul class="journal">
            @for (r of resultats(); track r.evenementId) {
              <li><code>{{ r.routingKey }}</code> · {{ r.mode === 'rabbitmq' ? 'via RabbitMQ' : 'traité directement (RabbitMQ désactivé)' }}
                <br /><small class="mono">{{ r.evenementId }}</small></li>
            }
          </ul>
        }
      </aside>
    </div>
  `,
})
export class AdminSimulation {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(NotificationApi);
  private readonly etat = inject(EtatService);
  private readonly toast = inject(ToastService);
  protected readonly types = TYPES;
  // ces deux-là viennent du Catalogue (catalogue.events) : le simulateur ne sait pas les publier
  protected readonly listeTypes = LISTE_TYPES.filter((t) => t !== 'STOCK_BAS' && t !== 'PRODUIT_RETIRE');

  protected type: TypeNotification = 'COMMANDE_PAYEE';
  protected destinataire = this.auth.sub;
  protected commandeId: number | null = 154;
  protected numeroCommande = 'CMD-154';
  protected codeSuivi = 'LIV-2026-0042';
  protected produits = 'Tapis de Kairouan, Vase de Nabeul';
  protected readonly envoi = signal(false);
  protected readonly resultats = signal<SimulationResponse[]>([]);

  protected estCommande(): boolean {
    return this.type.startsWith('COMMANDE');
  }

  protected estSuggestion(): boolean {
    return this.type === 'SUGGESTION_PRETE';
  }

  protected cle(): string {
    const nom = this.type.toLowerCase();
    const i = nom.indexOf('_');
    return nom.slice(0, i) + '.' + nom.slice(i + 1);
  }

  protected publier(): void {
    const donnees: Record<string, string> = this.estSuggestion()
      ? { produits: this.produits }
      : this.estCommande()
      ? { numeroCommande: this.numeroCommande }
      : { codeSuivi: this.codeSuivi };
    this.envoi.set(true);
    this.api.simuler({
      type: this.type,
      destinataireIds: [this.destinataire.trim()],
      commandeId: this.estSuggestion() ? null : this.commandeId,
      donnees,
    }).subscribe({
      next: (r) => {
        this.envoi.set(false);
        this.resultats.update((l) => [r, ...l].slice(0, 5));
        this.toast.succes('Événement publié : la notification arrive…');
        // Laisse le temps au consommateur RabbitMQ de traiter le message, puis met la cloche à jour.
        setTimeout(() => this.etat.rafraichir(), 1500);
      },
      error: (e) => { this.envoi.set(false); this.toast.erreur(messageErreur(e)); },
    });
  }
}
