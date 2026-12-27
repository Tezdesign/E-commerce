import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { AvisApi, messageErreur } from '../core/avis-api.service';
import { EtatSimulation, NoteProduit } from '../core/models';
import { ToastService } from '../core/toast.service';

/** [admin] Joue le rôle de Commandes et de Catalogue tant que ces services ne sont pas branchés. */
@Component({
  selector: 'app-admin-simulation',
  imports: [FormsModule],
  template: `
    <header class="page-entete">
      <div>
        <h1>Simulation</h1>
        <p class="sous-titre">Joue le rôle de Commandes et de Catalogue, pour montrer Avis sans les autres services.</p>
      </div>
      <button type="button" class="btn secondaire" (click)="charger()">Actualiser</button>
    </header>
    @if (erreur(); as e) { <div class="vide grand">{{ e }}</div> }
    @if (etat(); as s) {
      <div class="deux-colonnes">
        <form class="carte formulaire" (ngSubmit)="livrer()">
          <h2>Commandes : livrer un produit</h2>
          <label>Client
            <select name="client" [(ngModel)]="clientId">
              @for (c of clients; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }
            </select>
          </label>
          <label>Produit
            <select name="produit" [(ngModel)]="produitId">
              @for (p of produits(); track p.produitId) { <option [ngValue]="p.produitId">{{ p.nom }}</option> }
            </select>
          </label>
          <div class="actions"><button class="btn" type="submit" [disabled]="!produitId">Marquer comme livré</button></div>
          <label class="case">
            <input type="checkbox" name="panne" [ngModel]="s.commandesEnPanne" (ngModelChange)="panne($event)" />
            <span>Simuler une panne de Commandes (publier un avis répond 503)</span>
          </label>
        </form>

        <form class="carte formulaire" (ngSubmit)="publierProduit(false)">
          <h2>Catalogue : publier ou retirer un produit</h2>
          <label>Numéro du produit <input type="number" name="id" min="1" [(ngModel)]="nouveauId" /></label>
          <label>Nom <input name="nom" maxlength="200" [(ngModel)]="nouveauNom" placeholder="Bol en terre cuite" /></label>
          <div class="actions">
            <button class="btn" type="submit" [disabled]="!nouveauId || !nouveauNom.trim()">Publier</button>
            <button class="btn secondaire" type="button" [disabled]="!nouveauId" (click)="publierProduit(true)">Retirer du catalogue</button>
          </div>
          <small class="sous-titre">{{ s.rabbitActif ? "L'événement passe par RabbitMQ." : 'RabbitMQ est désactivé : traitement direct.' }}</small>
        </form>
      </div>

      <h2>Derniers événements d'Avis</h2>
      <div class="tableau-conteneur">
        <table class="tableau">
          <thead><tr><th>Clé</th><th>Contenu (JSON)</th><th>RabbitMQ</th></tr></thead>
          <tbody>
            @for (e of s.evenements; track $index) {
              <tr>
                <td><code>{{ e.cle }}</code></td>
                <td class="mono">{{ e.contenu }}</td>
                <td>{{ e.publie ? 'Envoyé' : 'En attente' }}</td>
              </tr>
            } @empty { <tr><td colspan="3" class="vide">Aucun événement.</td></tr> }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class AdminSimulation implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);
  protected readonly etat = signal<EtatSimulation | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly produits = signal<NoteProduit[]>([]);

  /** Comptes clients du realm (Backend/keycloak/tunicraft-realm.json) */
  protected readonly clients = [
    { id: '33333333-3333-4333-8333-333333333333', nom: 'client' },
    { id: '44444444-4444-4444-8444-444444444444', nom: 'amira' },
  ];
  /** Compte "artisan" du realm : les produits publiés ici lui appartiennent */
  private readonly artisanId = '22222222-2222-4222-8222-222222222222';
  protected clientId = this.clients[0].id;
  protected produitId: number | null = null;
  protected nouveauId: number | null = null;
  protected nouveauNom = '';

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    this.api.etatSimulation().subscribe({
      next: (s) => { this.etat.set(s); this.erreur.set(null); },
      error: (e) => this.erreur.set(e.status === 403 || e.status === 404
        ? 'La simulation est désactivée : Avis appelle le vrai service Commandes.' : messageErreur(e)),
    });
    this.api.produits(0, 50).subscribe((p) => {
      this.produits.set(p.content);
      this.produitId ??= p.content[0]?.produitId ?? null;
    });
  }

  protected livrer(): void {
    if (this.produitId) this.executer(this.api.simulerAchat(this.clientId, this.produitId), 'Commande livrée : le client peut donner son avis');
  }

  protected panne(active: boolean): void {
    this.executer(this.api.simulerPanne(active), active ? 'Commandes est « en panne »' : 'Commandes fonctionne à nouveau');
  }

  protected publierProduit(retire: boolean): void {
    if (!this.nouveauId) return;
    this.executer(this.api.simulerProduit(this.nouveauId, this.nouveauNom.trim(), this.artisanId, retire),
      retire ? 'Produit retiré : ses avis sont cachés' : 'Produit publié');
  }

  private executer(action: Observable<unknown>, succes: string): void {
    action.subscribe({
      next: () => { this.toast.succes(succes); setTimeout(() => this.charger(), 400); }, // RabbitMQ : traitement asynchrone
      error: (e) => { this.toast.erreur(messageErreur(e)); this.charger(); },
    });
  }
}
