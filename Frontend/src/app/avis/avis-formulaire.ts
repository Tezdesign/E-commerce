import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { Avis } from './models';
import { ToastService } from '../notifications/core/etat.service';

const LIBELLES = ['', 'Très déçu', 'Déçu', 'Correct', 'Satisfait', 'Excellent'];

/** Publier un avis, ou modifier un avis existant. */
@Component({
  selector: 'app-avis-formulaire',
  imports: [FormsModule],
  template: `
    <form class="carte formulaire" (ngSubmit)="enregistrer()">
      <h2>{{ avis() ? 'Modifier mon avis' : 'Donner mon avis' }}</h2>
      <fieldset class="choix-etoiles">
        <legend>Ma note</legend>
        <div class="rangee" (mouseleave)="survol.set(0)">
          @for (n of [1, 2, 3, 4, 5]; track n) {
            <label [class.active]="n <= affichee()" (mouseenter)="survol.set(n)">
              <input type="radio" name="note" [value]="n" [ngModel]="note()" (ngModelChange)="note.set($event)"
                     [attr.aria-label]="n + ' sur 5 : ' + libelles[n]" />★
            </label>
          }
          <span class="libelle">{{ libelles[affichee()] }}</span>
        </div>
      </fieldset>
      <label>Titre <small>facultatif</small>
        <input name="titre" [ngModel]="titre()" (ngModelChange)="titre.set($event)" maxlength="120" />
      </label>
      <label>Mon commentaire
        <textarea name="commentaire" rows="4" maxlength="2000" [ngModel]="commentaire()"
                  (ngModelChange)="commentaire.set($event)"
                  placeholder="Qualité, finition, emballage… qu'aimeriez-vous dire aux autres clients ?"></textarea>
        <span class="compteur-texte">{{ commentaire().length }} / 2000</span>
      </label>
      <div class="actions">
        <button class="btn" type="submit" [disabled]="!complet() || envoi()">
          {{ envoi() ? 'Envoi…' : avis() ? 'Enregistrer' : 'Publier mon avis' }}
        </button>
        @if (avis()) {
          <button class="btn secondaire" type="button" (click)="annule.emit()">Annuler</button>
        }
      </div>
    </form>
  `,
})
export class AvisFormulaire implements OnInit {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);

  readonly produitId = input.required<number>();
  readonly avis = input<Avis | null>(null);
  readonly enregistre = output<Avis>();
  readonly annule = output<void>();

  protected readonly libelles = LIBELLES;
  protected readonly note = signal(0);
  protected readonly survol = signal(0);
  protected readonly titre = signal('');
  protected readonly commentaire = signal('');
  protected readonly envoi = signal(false);
  protected readonly affichee = computed(() => this.survol() || this.note());
  protected readonly complet = computed(() => this.note() > 0 && this.commentaire().trim().length > 0);

  ngOnInit(): void {
    const a = this.avis();
    if (a) {
      this.note.set(a.note);
      this.titre.set(a.titre ?? '');
      this.commentaire.set(a.commentaire);
    }
  }

  protected enregistrer(): void {
    if (!this.complet() || this.envoi()) return;
    const existant = this.avis();
    const saisie = { note: this.note(), titre: this.titre(), commentaire: this.commentaire() };
    this.envoi.set(true);
    (existant ? this.api.modifier(existant.id, saisie) : this.api.publier(this.produitId(), saisie)).subscribe({
      next: (a) => {
        this.envoi.set(false);
        this.toast.succes(existant ? 'Avis modifié' : 'Merci, votre avis est publié');
        this.enregistre.emit(a);
      },
      error: (e) => {
        this.envoi.set(false); // la saisie est conservée : le client peut réessayer
        this.toast.erreur(messageErreur(e));
      },
    });
  }
}
