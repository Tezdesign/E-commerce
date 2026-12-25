import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ToastService } from '../core/etat.service';
import { LISTE_TYPES, Modele, ModeleRequest, TYPES, TypeNotification } from '../core/models';
import { NotificationApi, messageErreur } from '../core/notification-api.service';
import { apercu } from '../shared/format';

const EXEMPLE: Record<string, string> = { numeroCommande: 'CMD-154', commandeId: '154', codeSuivi: 'LIV-2026-0042', produits: 'Tapis de Kairouan, Vase de Nabeul' };

/** [admin] Modèles de messages : modifier le texte, activer / désactiver, créer. */
@Component({
  selector: 'app-admin-modeles',
  host: { class: 'notifs' },
  imports: [FormsModule],
  template: `
    <header class="page-entete">
      <div>
        <h1>Modèles de messages</h1>
        <p class="sous-titre">Chaque type d'événement produit un message à partir de son modèle.
          Les variables s'écrivent <code>{{ '{{' }}numeroCommande{{ '}}' }}</code>, <code>{{ '{{' }}codeSuivi{{ '}}' }}</code>, <code>{{ '{{' }}commandeId{{ '}}' }}</code>, <code>{{ '{{' }}produits{{ '}}' }}</code>.</p>
      </div>
      @if (typesLibres().length > 0 && !edition()) {
        <button type="button" class="btn" (click)="nouveau()">Nouveau modèle</button>
      }
    </header>

    @if (edition(); as e) {
      <form class="carte formulaire" (ngSubmit)="enregistrer()">
        <h2>{{ e.id ? 'Modifier le modèle' : 'Nouveau modèle' }}</h2>
        <label>Type d'événement
          <select name="code" [(ngModel)]="e.form.code" [disabled]="!!e.id" required>
            @for (t of (e.id ? [e.form.code] : typesLibres()); track t) {
              <option [value]="t">{{ types[t].libelle }} ({{ t }})</option>
            }
          </select>
        </label>
        <label>Titre
          <input name="titre" [(ngModel)]="e.form.titreModele" required maxlength="150" />
        </label>
        <label>Contenu
          <textarea name="contenu" rows="3" [(ngModel)]="e.form.contenuModele" required maxlength="1000"></textarea>
        </label>
        <label class="case"><input type="checkbox" name="actif" [(ngModel)]="e.form.actif" /> Actif</label>
        <div class="apercu">
          <span>Aperçu avec des données d'exemple</span>
          <strong>{{ e.form.titreModele }}</strong>
          <p>{{ rendu(e.form.contenuModele) }}</p>
        </div>
        <div class="actions">
          <button class="btn" type="submit">Enregistrer</button>
          <button class="btn secondaire" type="button" (click)="edition.set(null)">Annuler</button>
        </div>
      </form>
    }

    <div class="grille-modeles">
      @for (m of modeles(); track m.id) {
        <article class="carte modele" [class.inactif]="!m.actif">
          <div class="modele-entete">
            <span>{{ types[m.code].icone }} <b>{{ types[m.code].libelle }}</b></span>
            <label class="interrupteur" [title]="m.actif ? 'Désactiver' : 'Activer'">
              <input type="checkbox" [checked]="m.actif" (change)="basculer(m)" />
              <span>{{ m.actif ? 'Actif' : 'Inactif' }}</span>
            </label>
          </div>
          <strong>{{ m.titreModele }}</strong>
          <p>{{ m.contenuModele }}</p>
          <div class="actions">
            <code>{{ m.code }}</code>
            <button type="button" class="btn-lien" (click)="modifier(m)">Modifier</button>
          </div>
        </article>
      }
    </div>
  `,
})
export class AdminModeles implements OnInit {
  private readonly api = inject(NotificationApi);
  private readonly toast = inject(ToastService);
  protected readonly types = TYPES;
  protected readonly modeles = signal<Modele[]>([]);
  protected readonly edition = signal<{ id: number | null; form: ModeleRequest } | null>(null);
  /** Types qui n'ont pas encore de modèle (un seul modèle par type). */
  protected readonly typesLibres = computed<TypeNotification[]>(() =>
    LISTE_TYPES.filter((t) => !this.modeles().some((m) => m.code === t)));

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    this.api.modeles().subscribe({
      next: (m) => this.modeles.set(m),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected rendu(texte: string): string {
    return apercu(texte ?? '', EXEMPLE);
  }

  protected nouveau(): void {
    this.edition.set({ id: null, form: { code: this.typesLibres()[0], titreModele: '', contenuModele: '', actif: true } });
  }

  protected modifier(m: Modele): void {
    this.edition.set({ id: m.id, form: { code: m.code, titreModele: m.titreModele, contenuModele: m.contenuModele, actif: m.actif } });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected enregistrer(): void {
    const e = this.edition();
    if (!e) return;
    const appel = e.id ? this.api.modifierModele(e.id, e.form) : this.api.creerModele(e.form);
    appel.subscribe({
      next: () => { this.toast.succes('Modèle enregistré'); this.edition.set(null); this.charger(); },
      error: (err) => this.toast.erreur(messageErreur(err)),
    });
  }

  protected basculer(m: Modele): void {
    this.api.changerActivation(m.id, !m.actif).subscribe({
      next: () => { this.toast.succes(`Modèle ${m.actif ? 'désactivé' : 'activé'}`); this.charger(); },
      error: (e) => { this.toast.erreur(messageErreur(e)); this.charger(); },
    });
  }
}
