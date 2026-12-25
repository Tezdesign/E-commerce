import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { PaiementApi, messageErreur } from '../core/api';
import { AuthService } from '../core/auth';
import { LIBELLES_METHODE, MethodePaiement, Transaction } from '../core/models';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { ToastService } from '../ui/toast';
import { StatutBadge } from './statut-badge';

type EtatEtape = 'attente' | 'encours' | 'ok' | 'ko';

interface Etape {
  titre: string;
  detail: string;
  icone: string;
}

/**
 * Payer une commande : POST /paiements via la Gateway.
 * - Le client ne choisit pas son clientId : il vient de son jeton (CLI-010 pour cli-010).
 * - Une cle d'idempotence est creee pour ce paiement et reutilisee si on reclique :
 *   le serveur renvoie alors la meme transaction (200) au lieu d'en creer une seconde.
 * - Le suivi anime montre les etapes du traitement cote serveur.
 */
@Component({
  selector: 'app-payer',
  imports: [ReactiveFormsModule, DecimalPipe, RouterLink, StatutBadge, Icon, Panel],
  template: `
    <header class="page-head reveal">
      <div>
        <h1>Payer une commande</h1>
        <p class="sub">Paiement sécurisé via l'API Gateway, vérifié par le service Commandes.</p>
      </div>
    </header>

    <div class="grid-pay">
      <app-panel titre="Informations de paiement" sousTitre="POST /paiements" icone="card" [delai]="60" [repliable]="false">
      <form class="form" [formGroup]="form" (ngSubmit)="payer()">

        <div class="row-2">
          <label class="field">
            <span>Commande</span>
            <div class="input-icon">
              <app-icon name="receipt" [size]="16" />
              <input formControlName="commandeId" placeholder="CMD-TEST-101" />
            </div>
          </label>
          <label class="field">
            <span>Client</span>
            <div class="input-icon">
              <app-icon [name]="auth.estAdmin ? 'user' : 'lock'" [size]="16" />
              <input formControlName="clientId" [readonly]="!auth.estAdmin" />
            </div>
          </label>
        </div>
        <p class="help">
          Commandes de test : <code>CMD-TEST-…</code> (toujours payable, client CLI-010),
          <code>CMD-1001</code>, <code>CMD-1002</code>, <code>CMD-1003</code> (CLI-011).
          @if (!auth.estAdmin) { Le client est fixé par votre jeton. }
        </p>

        <label class="field">
          <span>Montant</span>
          <div class="amount-input">
            <input type="number" step="0.001" min="0.001" formControlName="montant" />
            <span class="currency">TND</span>
          </div>
        </label>

        <div class="field">
          <span>Moyen de paiement</span>
          <div class="methods">
            @for (m of methodes; track m.id) {
              <button type="button" class="method" [class.selected]="form.value.methode === m.id" (click)="form.patchValue({ methode: m.id })">
                <app-icon [name]="m.icone" [size]="20" />
                <span class="method-name">{{ libelles[m.id] }}</span>
                <span class="method-hint">{{ m.hint }}</span>
                <span class="method-check"><app-icon name="check" [size]="12" [stroke]="3" /></span>
              </button>
            }
          </div>
        </div>

        <div class="idem">
          <app-icon name="key" [size]="15" />
          <span>Idempotency-Key</span>
          <code>{{ cle() }}</code>
          <button type="button" class="btn-link" (click)="nouvelleCle()">Régénérer</button>
        </div>

        <button class="btn primary big" type="submit" [disabled]="form.invalid || envoi()">
          @if (envoi()) {
            <span class="spinner"></span> Traitement en cours…
          } @else {
            <app-icon name="lock" [size]="16" /> Payer {{ form.value.montant | number: '1.3-3' }} TND
          }
        </button>
      </form>
      </app-panel>

      <app-panel titre="Suivi du traitement" sousTitre="côté serveur" icone="activity" [delai]="140" [repliable]="false">
        <ol class="pipeline">
          @for (e of etapes; track e.titre; let i = $index) {
            <li class="pipe-step" [class]="'pipe-step st-' + etats()[i]">
              <span class="pipe-dot">
                @switch (etats()[i]) {
                  @case ('ok') { <app-icon name="check" [size]="14" [stroke]="3" /> }
                  @case ('ko') { <app-icon name="x" [size]="14" [stroke]="3" /> }
                  @case ('encours') { <span class="spinner small"></span> }
                  @default { <app-icon [name]="e.icone" [size]="14" /> }
                }
              </span>
              <div>
                <div class="pipe-title">{{ e.titre }}</div>
                <div class="pipe-detail">{{ e.detail }}</div>
              </div>
            </li>
          }
        </ol>

        @if (erreur()) {
          <div class="alert error pop"><app-icon name="alert" [size]="16" /> <span>{{ erreur() }}</span></div>
        }

        @if (resultat(); as t) {
          <div class="receipt pop" [class.refuse]="t.statut === 'REFUSEE'">
            <div class="receipt-head">
              <svg class="check-anim" viewBox="0 0 52 52" aria-hidden="true">
                <circle cx="26" cy="26" r="24" />
                @if (t.statut === 'REFUSEE') {
                  <path d="M18 18 34 34M34 18 18 34" />
                } @else {
                  <path d="M15 27 23 35 38 18" />
                }
              </svg>
              <div>
                <div class="receipt-title">
                  {{ t.statut === 'REFUSEE' ? 'Paiement refusé' : t.statut === 'EN_ATTENTE' ? 'Paiement en attente' : 'Paiement accepté' }}
                </div>
                <div class="muted small">Transaction #{{ t.id }} · HTTP {{ codeHttp() }}{{ codeHttp() === 200 ? ' (clé déjà utilisée, aucun double débit)' : '' }}</div>
              </div>
              <app-statut [statut]="t.statut" />
            </div>
            <dl class="dl">
              <dt>Montant</dt><dd><b>{{ t.montant | number: '1.3-3' }} {{ t.devise }}</b></dd>
              <dt>Commande</dt><dd>{{ t.commandeId }}</dd>
              <dt>Client</dt><dd>{{ t.clientId }}</dd>
              <dt>Moyen</dt><dd>{{ libelles[t.methode] }}</dd>
              <dt>Référence</dt><dd><code>{{ t.referenceExterne ?? '—' }}</code></dd>
              @if (location()) {
                <dt>Location</dt><dd><code>{{ location() }}</code></dd>
              }
            </dl>
            <div class="actions">
              <a class="btn" [routerLink]="['/transactions', t.id]">Voir le détail</a>
              <a class="btn" routerLink="/facturation"><app-icon name="receipt" [size]="15" /> Factures</a>
            </div>
          </div>
        } @else if (!envoi() && !erreur()) {
          <div class="tips">
            <div class="tip"><app-icon name="info" [size]="15" /> Plus de 5000 TND : refusé par la passerelle.</div>
            <div class="tip"><app-icon name="info" [size]="15" /> Virement : reste en attente jusqu'au webhook.</div>
            <div class="tip"><app-icon name="info" [size]="15" /> Commande déjà payée : 409. Autre client : 403.</div>
            <div class="tip"><app-icon name="info" [size]="15" /> Recliquer avec la même clé : 200, même transaction.</div>
          </div>
        }
      </app-panel>
    </div>
  `,
})
export class Payer implements OnDestroy {
  protected auth = inject(AuthService);
  private api = inject(PaiementApi);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  methodes: { id: MethodePaiement; icone: string; hint: string }[] = [
    { id: 'CARTE_BANCAIRE', icone: 'card', hint: 'Immédiat' },
    { id: 'E_DINAR', icone: 'wallet', hint: 'Immédiat' },
    { id: 'VIREMENT', icone: 'route', hint: 'Différé' },
  ];
  libelles = LIBELLES_METHODE;

  etapes: Etape[] = [
    { titre: 'Vérification de la commande', detail: 'Service Commandes via OpenFeign', icone: 'search' },
    { titre: 'Débit par la passerelle', detail: 'Carte, e-Dinar ou virement', icone: 'card' },
    { titre: 'Émission de la facture', detail: 'TVA 19 %, PDF', icone: 'receipt' },
    { titre: 'Notification des services', detail: 'Événement RabbitMQ', icone: 'activity' },
  ];

  form = this.fb.nonNullable.group({
    commandeId: ['CMD-TEST-' + Math.floor(100 + Math.random() * 900), Validators.required],
    clientId: [this.auth.estAdmin ? 'CLI-010' : this.auth.clientId, Validators.required],
    montant: [119, [Validators.required, Validators.min(0.001)]],
    methode: ['CARTE_BANCAIRE' as MethodePaiement, Validators.required],
  });

  cle = signal(crypto.randomUUID());
  envoi = signal(false);
  erreur = signal('');
  resultat = signal<Transaction | null>(null);
  codeHttp = signal(0);
  location = signal('');
  etats = signal<EtatEtape[]>(['attente', 'attente', 'attente', 'attente']);
  private minuteurs: ReturnType<typeof setTimeout>[] = [];

  constructor() {
    // Pre-remplissage depuis l'assistant : /payer?commandeId=CMD-...&montant=119&methode=E_DINAR
    const p = inject(ActivatedRoute).snapshot.queryParamMap;
    const commandeId = p.get('commandeId');
    const montant = Number(p.get('montant'));
    const methode = p.get('methode') as MethodePaiement | null;
    if (commandeId) this.form.patchValue({ commandeId });
    if (montant > 0) this.form.patchValue({ montant });
    if (methode && this.methodes.some((m) => m.id === methode)) this.form.patchValue({ methode });
  }

  ngOnDestroy(): void {
    this.minuteurs.forEach(clearTimeout);
  }

  nouvelleCle(): void {
    this.cle.set(crypto.randomUUID());
  }

  payer(): void {
    if (this.form.invalid) return;
    this.envoi.set(true);
    this.erreur.set('');
    this.resultat.set(null);
    this.etats.set(['encours', 'attente', 'attente', 'attente']);
    const debut = Date.now();
    const v = this.form.getRawValue();

    this.api
      .payer(
        { commandeId: v.commandeId.trim(), clientId: v.clientId.trim(), montant: Number(v.montant), methode: v.methode },
        this.cle(),
      )
      .subscribe({
        next: (rep) => {
          const t = rep.body!;
          // On laisse l'animation durer au moins 1,2 s pour que chaque etape soit visible
          // Refusee : echec a l'etape 2 ; en attente (virement) : s'arrete apres l'etape 2 ; sinon tout reussit
          const derniere = t.statut === 'REFUSEE' || t.statut === 'EN_ATTENTE' ? 1 : this.etapes.length - 1;
          this.derouler(Math.max(0, 1200 - (Date.now() - debut)), derniere, t.statut === 'REFUSEE', () => {
            this.codeHttp.set(rep.status);
            this.location.set(rep.headers.get('Location') ?? '');
            this.resultat.set(t);
            this.envoi.set(false);
            if (t.statut === 'REFUSEE') {
              this.toast.erreur('Paiement refusé', 'La passerelle a refusé le débit.');
            } else {
              this.toast.succes(
                rep.status === 200 ? 'Transaction déjà enregistrée' : 'Paiement accepté',
                `${Number(t.montant).toFixed(3)} TND · ${t.commandeId}`,
              );
            }
          });
        },
        error: (e: HttpErrorResponse) => {
          // 400/403/404/409/502 : la commande n'est pas payable ; 503 : passerelle ou service indisponible
          const etapeKo = e.status === 503 ? 1 : 0;
          this.derouler(400, etapeKo, true, () => {
            this.erreur.set(messageErreur(e));
            this.envoi.set(false);
            this.toast.erreur('Paiement impossible', messageErreur(e));
          });
        },
      });
  }

  /** Fait avancer les etapes une par une jusqu'a "derniere", qui finit en echec si echec = true */
  private derouler(delaiInitial: number, derniere: number, echec: boolean, fin: () => void): void {
    this.minuteurs.forEach(clearTimeout);
    const pas = Math.max(180, delaiInitial / (derniere + 1));
    for (let i = 0; i <= derniere; i++) {
      this.minuteurs.push(
        setTimeout(() => {
          this.etats.update((l) =>
            l.map((s, j) => {
              if (j < i) return 'ok';
              if (j === i) return i === derniere && echec ? 'ko' : 'ok';
              if (j === i + 1 && i < derniere) return 'encours';
              return s;
            }),
          );
          if (i === derniere) fin();
        }, pas * (i + 1)),
      );
    }
  }
}
