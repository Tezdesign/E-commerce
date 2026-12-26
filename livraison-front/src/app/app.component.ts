import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { keycloak, isAdmin } from './auth';
@Component({ selector: 'app-root', standalone: true, imports: [RouterOutlet, RouterLink, RouterLinkActive], template: `
<aside>
  <h2>Livraisons<br>artisans</h2>
  <nav>
    <a routerLink="/" routerLinkActive="on" [routerLinkActiveOptions]="{exact:true}">Tableau de bord</a>
    <a routerLink="/livraisons" routerLinkActive="on">Livraisons</a>
    <a routerLink="/tournees" routerLinkActive="on">Tournées</a>
    <a routerLink="/livreurs" routerLinkActive="on">Livreurs</a>
  </nav>
  <footer>{{ user }}<small>{{ admin ? 'Administrateur' : 'Utilisateur' }}</small><button (click)="logout()">Se déconnecter</button></footer>
</aside>
<main><router-outlet/></main>` })
export class AppComponent {
  user = keycloak.tokenParsed?.['preferred_username']; admin = isAdmin();
  logout() { keycloak.logout(); }
}
