import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import Keycloak from 'keycloak-js';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html'
})
export class App {
  protected readonly keycloak = inject(Keycloak);

  protected login() {
    this.keycloak.login({ redirectUri: location.href });
  }

  protected logout() {
    this.keycloak.logout({ redirectUri: location.origin + '/' });
  }
}
