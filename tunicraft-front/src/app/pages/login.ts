import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth';
import { Icon } from '../ui/icon';
import { MedinaAnim } from '../ui/medina-anim';

/** Connexion : le jeton est demande a Keycloak (realm tunicraft), comme la requete Postman 0a */
@Component({
  selector: 'app-login',
  imports: [FormsModule, Icon, MedinaAnim],
  template: `
    <div class="login-page">
      <section class="login-art">
        <svg class="zellige" aria-hidden="true">
          <defs>
            <pattern id="zl" width="64" height="64" patternUnits="userSpaceOnUse">
              <path d="M32 0 64 32 32 64 0 32Z" fill="none" stroke="currentColor" stroke-width="1"/>
              <path d="M32 14 50 32 32 50 14 32Z" fill="none" stroke="currentColor" stroke-width="1"/>
              <circle cx="32" cy="32" r="4" fill="currentColor"/>
              <circle cx="0" cy="0" r="3" fill="currentColor"/><circle cx="64" cy="64" r="3" fill="currentColor"/>
            </pattern>
          </defs>
          <rect width="100%" height="100%" fill="url(#zl)"/>
        </svg>
        <div class="login-art-content">
          <div class="brand light">
            <span class="brand-mark">
              <svg viewBox="0 0 32 32" width="20" height="20" aria-hidden="true">
                <path d="M16 2 30 16 16 30 2 16Z" fill="none" stroke="currentColor" stroke-width="2.4"/>
                <path d="M16 9 23 16 16 23 9 16Z" fill="currentColor"/>
              </svg>
            </span>
            <span class="brand-name">TuniCraft <b>Pay</b></span>
          </div>

          <span class="art-tag"><span class="live-dot"></span> Microservice Paiement · en ligne</span>

          <app-medina-anim />

          <div class="quote-card">
            <span class="quote-mark">“</span>
            @for (c of cas; track c.role; let i = $index) {
              @if (i === casActif()) {
                <div class="quote-body">
                  <p>{{ c.texte }}</p>
                  <div class="quote-who">
                    <span class="quote-avatar" [style.background]="c.couleur"><app-icon [name]="c.icone" [size]="15" /></span>
                    <div><b>{{ c.role }}</b><span>{{ c.lieu }}</span></div>
                  </div>
                </div>
              }
            }
            <div class="quote-foot">
              <span class="quote-count">{{ casActif() + 1 }} / {{ cas.length }}</span>
              <div class="quote-dots">
                @for (c of cas; track c.role; let i = $index) {
                  <button [class.active]="i === casActif()" (click)="allerCas(i)" [attr.aria-label]="'Cas ' + (i + 1)">
                    @if (i === casActif() && !pause()) { <span class="dot-fill"></span> }
                  </button>
                }
              </div>
              <button class="quote-pause" (click)="pause.set(!pause())" [attr.aria-label]="pause() ? 'Reprendre' : 'Pause'">
                @if (pause()) {
                  <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor"><path d="M7 5v14l12-7z"/></svg>
                } @else {
                  <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>
                }
              </button>
            </div>
          </div>

          <div class="tech">
            <span>Propulsé par</span>
            @for (t of technos; track t) { <em>{{ t }}</em> }
          </div>
        </div>
      </section>

      <section class="login-side">
        <form class="login-card" (ngSubmit)="connecter()">
          <h1>Connexion</h1>
          <p class="muted">Identifiez-vous avec votre compte du realm <b>tunicraft</b>.</p>

          <label class="field">
            <span>Utilisateur</span>
            <div class="input-icon">
              <app-icon name="user" [size]="16" />
              <input name="username" [(ngModel)]="username" autocomplete="username" required placeholder="ahmed" />
            </div>
          </label>
          <label class="field">
            <span>Mot de passe</span>
            <div class="input-icon">
              <app-icon name="lock" [size]="16" />
              <input name="password" [type]="voir() ? 'text' : 'password'" [(ngModel)]="password" autocomplete="current-password" required placeholder="••••••••" />
              <button type="button" class="eye" (click)="voir.set(!voir())">{{ voir() ? 'Cacher' : 'Voir' }}</button>
            </div>
          </label>

          @if (erreur()) {
            <div class="alert error pop shake"><app-icon name="alert" [size]="16" /> {{ erreur() }}</div>
          }

          <button class="btn primary big full" type="submit" [disabled]="envoi() || !username || !password">
            @if (envoi()) { <span class="spinner"></span> Connexion… } @else { Se connecter <app-icon name="chevron" [size]="16" /> }
          </button>

          <div class="comptes">
            <div class="comptes-title">Comptes de démonstration</div>
            @for (c of comptes; track c.u) {
              <button type="button" class="compte" [class.selected]="username === c.u" (click)="username = c.u; password = c.p">
                <span class="mini-avatar" [class.admin]="c.role === 'ADMIN'">{{ c.u.charAt(0).toUpperCase() }}</span>
                <span class="grow"><b>{{ c.u }}</b></span>
                <span class="role-tag" [class.admin]="c.role === 'ADMIN'">{{ c.role }}</span>
              </button>
            }
          </div>
        </form>
      </section>
    </div>
  `,
})
export class Login implements OnDestroy {
  private auth = inject(AuthService);
  private router = inject(Router);

  username = '';
  password = '';
  envoi = signal(false);
  voir = signal(false);
  erreur = signal('');

  /** Cas d'usage (scenarios de demonstration, pas des temoignages reels) */
  cas = [
    { role: 'Artisane potière', lieu: 'Cas d\'usage · Nabeul', icone: 'card', couleur: '#c2553a',
      texte: 'Le client paie sa commande de poteries en ligne : la facture PDF part tout de suite, et je vois l\'encaissement dans mon tableau de bord.' },
    { role: 'Administrateur TuniCraft', lieu: 'Cas d\'usage · Tunis', icone: 'shield', couleur: '#1d64a0',
      texte: 'Une commande est annulée ? Le message RabbitMQ déclenche le remboursement automatique, sans jamais rembourser deux fois.' },
    { role: 'Client', lieu: 'Cas d\'usage · Sfax', icone: 'user', couleur: '#26b99a',
      texte: 'J\'ai cliqué deux fois sur « Payer » : grâce à la clé d\'idempotence, je n\'ai été débité qu\'une seule fois.' },
  ];
  casActif = signal(0);
  pause = signal(false);
  private minuterie = setInterval(() => {
    if (!this.pause()) this.casActif.set((this.casActif() + 1) % this.cas.length);
  }, 6000);

  ngOnDestroy(): void {
    clearInterval(this.minuterie);
  }

  allerCas(i: number): void {
    this.casActif.set(i);
  }

  technos = ['Spring Boot', 'Eureka', 'Gateway', 'Keycloak', 'RabbitMQ', 'Docker', 'Angular'];

  comptes = [
    { u: 'ahmed', p: 'ahmed123', role: 'ADMIN' },
    { u: 'cli-010', p: 'cli010', role: 'CLIENT' },
    { u: 'cli-011', p: 'cli011', role: 'CLIENT' },
  ];

  async connecter(): Promise<void> {
    this.envoi.set(true);
    this.erreur.set('');
    try {
      await this.auth.connecter(this.username.trim(), this.password);
      await this.router.navigateByUrl('/');
    } catch (e) {
      const status = e instanceof HttpErrorResponse ? e.status : 0;
      this.erreur.set(
        status === 401
          ? 'Utilisateur ou mot de passe incorrect.'
          : status === 0 || status >= 500
            ? 'Keycloak ne répond pas (http://localhost:8080). Vérifie : docker compose ps'
            : `Erreur ${status} pendant la connexion.`,
      );
    } finally {
      this.envoi.set(false);
    }
  }
}
