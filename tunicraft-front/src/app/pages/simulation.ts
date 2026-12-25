import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { catchError, of } from 'rxjs';
import { PaiementApi, messageErreur } from '../core/api';
import { Sante } from '../core/models';
import { Icon } from '../ui/icon';
import { Panel } from '../ui/panel';
import { ToastService } from '../ui/toast';

/**
 * ADMIN : simuler une panne de la passerelle de paiement et observer la reaction du systeme.
 * Les appels /simulation vont directement a Paiement (port 8084, via le proxy Angular) :
 * on peut donc retablir la passerelle meme quand Paiement est DOWN dans Eureka.
 */
@Component({
  selector: 'app-simulation',
  imports: [Icon, Panel],
  template: `
    <header class="page-head reveal">
      <div>
        <h1>Simulation de panne</h1>
        <p class="sub">Observez en direct la chaîne Actuator → Eureka → Gateway quand la passerelle tombe.</p>
      </div>
      <span class="live"><span class="live-dot"></span> En direct · 5 s</span>
    </header>

    <div class="grid-2">
      <app-panel titre="Passerelle de paiement" sousTitre="POST /simulation/passerelle" icone="power" [delai]="60">
        <div class="power" [class.down]="disponible() === false">
          <div class="power-ring">
            <app-icon name="power" [size]="34" [stroke]="2.2" />
          </div>
          <div>
            <div class="power-title">
              {{ disponible() === null ? 'État inconnu' : disponible() ? 'Opérationnelle' : 'En panne' }}
            </div>
            <div class="muted small">Passerelle simulée · carte, e-Dinar, virement</div>
          </div>
        </div>
        @if (erreur()) {
          <div class="alert error pop"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
        }
        <div class="actions">
          <button class="btn danger" (click)="panne()" [disabled]="disponible() === false || envoi()">
            <app-icon name="zap" [size]="16" /> Provoquer une panne
          </button>
          <button class="btn success" (click)="retablir()" [disabled]="disponible() === true || envoi()">
            <app-icon name="refresh" [size]="16" /> Rétablir
          </button>
        </div>
      </app-panel>

      <app-panel titre="Santé du microservice" sousTitre="/actuator/health" icone="activity" [delai]="120">
        <span panel-actions class="status-big" [class.down]="sante()?.status === 'DOWN'">{{ sante()?.status ?? '…' }}</span>
        <ul class="health-list">
          @for (c of composants(); track c.nom) {
            <li [class.down]="c.status === 'DOWN'">
              <span class="pulse"></span>
              <span class="grow">{{ c.nom }}</span>
              <span class="pill">{{ c.status }}</span>
            </li>
          }
        </ul>
      </app-panel>
    </div>

    <app-panel titre="Déroulé de la démonstration" sousTitre="Actuator → Eureka → Gateway" icone="route" [delai]="180">
      <ol class="flow">
        <li><span class="flow-n">1</span><div><b>Provoquer une panne</b><p>Le composant <code>passerelle</code> passe DOWN, donc tout le microservice est DOWN.</p></div></li>
        <li><span class="flow-n">2</span><div><b>Eureka</b><p>Après environ 30 s, PAIEMENT apparaît DOWN sur <code>localhost:8761</code>.</p></div></li>
        <li><span class="flow-n">3</span><div><b>API Gateway</b><p>Elle n'envoie plus de requêtes à Paiement : « Payer » répond 503.</p></div></li>
        <li><span class="flow-n">4</span><div><b>Rétablir</b><p>Tout repasse UP ; Eureka remet PAIEMENT en UP après environ 30 s.</p></div></li>
      </ol>
    </app-panel>
  `,
})
export class Simulation implements OnInit, OnDestroy {
  private api = inject(PaiementApi);
  private toast = inject(ToastService);

  disponible = signal<boolean | null>(null);
  sante = signal<Sante | null>(null);
  composants = signal<{ nom: string; status: string }[]>([]);
  erreur = signal('');
  envoi = signal(false);
  private minuterie?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    this.actualiser();
    this.minuterie = setInterval(() => this.actualiser(), 5000);
  }

  ngOnDestroy(): void {
    clearInterval(this.minuterie);
  }

  panne(): void {
    this.envoyer(this.api.panne());
  }

  retablir(): void {
    this.envoyer(this.api.retablir());
  }

  private envoyer(appel: ReturnType<PaiementApi['panne']>): void {
    this.envoi.set(true);
    this.erreur.set('');
    appel.subscribe({
      next: (r) => {
        this.disponible.set(r.passerelleDisponible);
        this.envoi.set(false);
        this.actualiser();
        if (r.passerelleDisponible) this.toast.succes('Passerelle rétablie', 'Paiement repasse UP.');
        else this.toast.erreur('Panne simulée', 'La passerelle ne répond plus : Paiement passe DOWN.');
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.toast.erreur('Action impossible', messageErreur(e));
        this.envoi.set(false);
      },
    });
  }

  private actualiser(): void {
    this.api.etatPasserelle().subscribe({
      next: (r) => this.disponible.set(r.passerelleDisponible),
      error: () => {},
    });
    this.api
      .santePaiement()
      .pipe(catchError((e) => of<Sante>(e?.error?.status ? e.error : { status: 'DOWN' })))
      .subscribe((s) => {
        this.sante.set(s);
        this.composants.set(
          Object.entries(s.components ?? {}).map(([nom, c]) => ({ nom, status: c.status })),
        );
      });
  }
}
