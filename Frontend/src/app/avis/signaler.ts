import { Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { messageErreur } from '../catalogue';
import { AvisApi } from './api';
import { MOTIFS, MotifSignalement } from './models';
import { ToastService } from '../notifications/core/etat.service';

/** Petit formulaire « Signaler cet avis ». */
@Component({
  selector: 'app-signaler',
  imports: [FormsModule],
  template: `
    <form class="signalement" (ngSubmit)="envoyer()">
      <label>Motif
        <select name="motif" [(ngModel)]="motif">
          @for (m of motifs; track m[0]) { <option [value]="m[0]">{{ m[1] }}</option> }
        </select>
      </label>
      <label>Précisions
        <input name="precisions" [(ngModel)]="precisions" maxlength="500" placeholder="facultatif" />
      </label>
      <button class="btn petit" type="submit" [disabled]="envoi()">Envoyer</button>
      <button class="btn secondaire petit" type="button" (click)="ferme.emit(false)">Annuler</button>
    </form>
  `,
})
export class Signaler {
  private readonly api = inject(AvisApi);
  private readonly toast = inject(ToastService);

  readonly avisId = input.required<number>();
  /** true si un signalement a été envoyé */
  readonly ferme = output<boolean>();

  protected readonly motifs = Object.entries(MOTIFS);
  protected readonly envoi = signal(false);
  protected motif: MotifSignalement = 'INJURIEUX';
  protected precisions = '';

  protected envoyer(): void {
    this.envoi.set(true);
    this.api.signaler(this.avisId(), this.motif, this.precisions).subscribe({
      next: () => { this.toast.succes('Merci, un administrateur examinera cet avis'); this.ferme.emit(true); },
      error: (e) => { this.envoi.set(false); this.toast.erreur(messageErreur(e)); },
    });
  }
}
