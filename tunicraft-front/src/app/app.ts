import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnDestroy, effect, inject, signal } from '@angular/core';
import { ActivatedRouteSnapshot, NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { PaiementApi } from './core/api';
import { AuthService } from './core/auth';
import { LIBELLES_STATUT, Transaction } from './core/models';
import { Icon } from './ui/icon';
import { Toasts } from './ui/toast';
import { Chat } from './ui/chat';

/**
 * Coquille de l'application (style tableau de bord d'administration) :
 * barre laterale avec profil et menu (repliable), barre du haut avec notifications et menu utilisateur.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Toasts, Chat, DatePipe, DecimalPipe],
  host: { '(document:click)': 'fermerMenus()' },
  template: `
    @if (!auth.connecte()) {
      <router-outlet />
    } @else {
      <div class="shell" [class.collapsed]="replie()">
        <aside class="sidebar">
          <div class="brand">
            <span class="brand-mark">
              <svg viewBox="0 0 32 32" width="20" height="20" aria-hidden="true">
                <path d="M16 2 30 16 16 30 2 16Z" fill="none" stroke="currentColor" stroke-width="2.4"/>
                <path d="M16 9 23 16 16 23 9 16Z" fill="currentColor"/>
              </svg>
            </span>
            <span class="brand-name">TuniCraft <b>Pay</b></span>
          </div>

          <div class="profile">
            <span class="profile-avatar">{{ initiales() }}<span class="online"></span></span>
            <div class="profile-text">
              <span class="profile-welcome">Bienvenue,</span>
              <span class="profile-name">{{ auth.nomComplet }}</span>
            </div>
          </div>

          <nav>
            <div class="nav-section">Général</div>
            <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }" title="Tableau de bord">
              <app-icon name="dashboard" /> <span>Tableau de bord</span>
            </a>
            <a routerLink="/payer" routerLinkActive="active" title="Payer une commande">
              <app-icon name="card" /> <span>Payer une commande</span>
            </a>
            <a routerLink="/transactions" routerLinkActive="active" title="Transactions">
              <app-icon name="list" /> <span>{{ auth.estAdmin ? 'Transactions' : 'Mes paiements' }}</span>
              @if (nbAujourdhui()) { <em class="nav-badge">{{ nbAujourdhui() }}</em> }
            </a>
            <a routerLink="/facturation" routerLinkActive="active" title="Factures">
              <app-icon name="receipt" /> <span>{{ auth.estAdmin ? 'Factures' : 'Mes factures' }}</span>
            </a>
            @if (auth.estAdmin) {
              <div class="nav-section">Supervision</div>
              <a routerLink="/admin/panne" routerLinkActive="active" title="Simulation de panne">
                <app-icon name="zap" /> <span>Simulation de panne</span>
                <em class="nav-live">LIVE</em>
              </a>
            }
          </nav>

          <div class="sidebar-foot">
            <a href="http://localhost:8761" target="_blank" rel="noopener" title="Eureka"><app-icon name="server" [size]="16" /></a>
            <a href="http://localhost:8085/swagger-ui.html" target="_blank" rel="noopener" title="Swagger (Gateway)"><app-icon name="file" [size]="16" /></a>
            <a href="http://localhost:15672" target="_blank" rel="noopener" title="RabbitMQ"><app-icon name="activity" [size]="16" /></a>
            <button (click)="auth.deconnecter()" title="Se déconnecter"><app-icon name="power" [size]="16" /></button>
          </div>
        </aside>

        <div class="main">
          <header class="topbar">
            <div class="topbar-left">
              <button class="burger" (click)="replie.set(!replie())" aria-label="Replier le menu">
                <span></span><span></span><span></span>
              </button>
              <div class="crumbs">
                <span class="crumb-root">TuniCraft</span>
                <app-icon name="chevron" [size]="13" />
                <span class="crumb-page">{{ page() }}</span>
              </div>
            </div>

            <div class="topbar-right">
              <span class="today">{{ maintenant | date: 'EEEE d MMMM' }}</span>

              <div class="dropdown" (click)="$event.stopPropagation()">
                <button class="icon-btn" (click)="basculer('notifs')" aria-label="Notifications">
                  <app-icon name="bell" [size]="18" />
                  @if (nbAujourdhui()) { <span class="bell-badge">{{ nbAujourdhui() }}</span> }
                </button>
                @if (menu() === 'notifs') {
                  <div class="menu menu-notifs">
                    <div class="menu-head">Derniers paiements <span class="muted small">{{ nbAujourdhui() }} aujourd'hui</span></div>
                    @for (t of notifications(); track t.id) {
                      <a class="notif" [routerLink]="['/transactions', t.id]" (click)="menu.set(null)">
                        <span class="notif-icon" [class]="'notif-icon s-' + t.statut"><app-icon name="card" [size]="14" /></span>
                        <span class="grow">
                          <b>{{ t.commandeId }}</b> · {{ t.montant | number: '1.3-3' }} TND
                          <small>{{ libelles[t.statut] }} · {{ t.dateCreation | date: 'd MMM HH:mm' }}</small>
                        </span>
                      </a>
                    } @empty {
                      <div class="muted small menu-empty">Aucun paiement.</div>
                    }
                    <a class="menu-foot" routerLink="/transactions" (click)="menu.set(null)">Voir toutes les transactions</a>
                  </div>
                }
              </div>

              <div class="dropdown" (click)="$event.stopPropagation()">
                <button class="user-chip" (click)="basculer('user')">
                  <span class="avatar">{{ initiales() }}</span>
                  <span class="user-name">{{ auth.nomComplet }}</span>
                  <app-icon name="chevron" [size]="13" class="rot-down" />
                </button>
                @if (menu() === 'user') {
                  <div class="menu menu-user">
                    <div class="menu-profile">
                      <span class="avatar big">{{ initiales() }}</span>
                      <div>
                        <b>{{ auth.nomComplet }}</b>
                        <div class="muted small">{{ auth.username }} · {{ auth.estAdmin ? 'Administrateur' : 'Client ' + auth.clientId }}</div>
                      </div>
                    </div>
                    <a routerLink="/transactions" (click)="menu.set(null)"><app-icon name="list" [size]="15" /> Mes transactions</a>
                    <a routerLink="/facturation" (click)="menu.set(null)"><app-icon name="receipt" [size]="15" /> Mes factures</a>
                    <button class="danger" (click)="auth.deconnecter()"><app-icon name="logout" [size]="15" /> Se déconnecter</button>
                  </div>
                }
              </div>
            </div>
          </header>

          <main class="content">
            <router-outlet />
          </main>

          <footer class="footer">
            TuniCraft · Microservice Paiement — Spring Boot, Eureka, Gateway, Keycloak, RabbitMQ, Angular
          </footer>
        </div>
      </div>
      <app-chat />
    }
    <app-toasts />
  `,
})
export class App implements OnDestroy {
  protected auth = inject(AuthService);
  private api = inject(PaiementApi);
  protected maintenant = new Date();
  protected libelles = LIBELLES_STATUT;
  protected page = signal('Tableau de bord');
  protected replie = signal(false);
  protected menu = signal<'notifs' | 'user' | null>(null);
  protected notifications = signal<Transaction[]>([]);
  protected nbAujourdhui = signal(0);
  private minuterie?: ReturnType<typeof setInterval>;

  constructor() {
    const router = inject(Router);
    router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => {
      let r: ActivatedRouteSnapshot = router.routerState.snapshot.root;
      while (r.firstChild) r = r.firstChild;
      const titre = typeof r.routeConfig?.title === 'string' ? r.routeConfig.title : '';
      this.page.set(titre.split(' · ')[0] || 'Tableau de bord');
      this.menu.set(null);
    });

    // Notifications : derniers paiements, rafraichis toutes les 30 s une fois connecte
    effect(() => {
      clearInterval(this.minuterie);
      if (this.auth.connecte()) {
        this.chargerNotifications();
        this.minuterie = setInterval(() => this.chargerNotifications(), 30_000);
      }
    });
  }

  ngOnDestroy(): void {
    clearInterval(this.minuterie);
  }

  protected basculer(m: 'notifs' | 'user'): void {
    this.menu.set(this.menu() === m ? null : m);
  }

  protected fermerMenus(): void {
    this.menu.set(null);
  }

  protected initiales(): string {
    return this.auth.nomComplet
      .split(' ')
      .map((m) => m.charAt(0))
      .join('')
      .slice(0, 2)
      .toUpperCase();
  }

  private chargerNotifications(): void {
    this.api.lister({ size: 100 }).subscribe({
      next: (p) => {
        const tri = [...p.content].sort((a, b) => b.id - a.id);
        this.notifications.set(tri.slice(0, 5));
        const jour = new Date().toDateString();
        this.nbAujourdhui.set(tri.filter((t) => new Date(t.dateCreation).toDateString() === jour).length);
      },
      error: () => {},
    });
  }
}
