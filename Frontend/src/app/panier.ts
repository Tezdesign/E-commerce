// Panier coulissant : logique reprise du front du service Commandes, avec le login et le style de cette application
import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import Keycloak from 'keycloak-js';
import { Observable, finalize, switchMap, tap } from 'rxjs';

import { messageErreur } from './catalogue';

export interface Ligne {
  produitId: number;
  nomProduit: string;
  prixUnitaire: number;
  quantite: number;
}

interface Panier {
  lignes: Ligne[];
}

@Injectable({ providedIn: 'root' })
export class PanierService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly keycloak = inject(Keycloak);

  readonly client = this.keycloak.hasRealmRole('CLIENT');
  // un visiteur voit le bouton (il mène à la connexion) ; artisan et admin n'achètent pas
  readonly peutAjouter = !this.keycloak.authenticated || this.client;

  readonly lignes = signal<Ligne[]>([]);
  readonly ouvert = signal(false);
  readonly message = signal('');
  readonly envoi = signal(false);
  // change à chaque commande passée : la page « Mes commandes » se recharge
  readonly passees = signal(0);
  readonly total = computed(() => this.lignes().reduce((s, l) => s + l.prixUnitaire * l.quantite, 0));
  readonly nombre = computed(() => this.lignes().reduce((s, l) => s + l.quantite, 0));

  ouvrir() {
    this.ouvert.set(true);
    this.charger();
  }

  charger() {
    this.executer(this.http.get<Panier>('/paniers/me'), (p) => this.lignes.set(p.lignes));
  }

  // le service remplace la quantité : on repart de celle du panier, relu à l'instant
  ajouter(produitId: number) {
    if (!this.keycloak.authenticated) {
      this.keycloak.login({ redirectUri: location.href });
      return;
    }
    this.ouvert.set(true);
    const ajout = this.http.get<Panier>('/paniers/me').pipe(
      tap((p) => this.lignes.set(p.lignes)),
      switchMap((p) => {
        const deja = p.lignes.find((l) => l.produitId === produitId)?.quantite ?? 0;
        return this.http.post<Panier>('/paniers/me/lignes', { produitId, quantite: deja + 1 });
      }),
    );
    this.executer(ajout, (p) => this.lignes.set(p.lignes));
  }

  quantite(produitId: number, quantite: number) {
    const requete: Observable<unknown> =
      quantite < 1
        ? this.http.delete(`/paniers/me/lignes/${produitId}`)
        : this.http.post('/paniers/me/lignes', { produitId, quantite });
    this.executer(requete, () => this.charger());
  }

  commander(adresseLivraison: string, methodePaiement: string, destinataireNom: string, destinataireTelephone: string) {
    this.envoi.set(true); // un double clic ne doit pas envoyer deux commandes
    const requete = this.http
      .post('/commandes', { adresseLivraison, methodePaiement, destinataireNom, destinataireTelephone })
      .pipe(finalize(() => this.envoi.set(false)));
    this.executer(requete, () => {
      this.ouvert.set(false);
      this.lignes.set([]);
      this.passees.update((n) => n + 1);
      this.router.navigateByUrl('/mes-commandes');
    });
  }

  private executer<T>(requete: Observable<T>, succes: (r: T) => void) {
    this.message.set('');
    requete.subscribe({
      next: succes,
      error: (e: HttpErrorResponse) => this.message.set(messageErreur(e)),
    });
  }
}

@Component({
  selector: 'app-panier',
  imports: [DecimalPipe],
  host: { '(document:keydown.escape)': 'panier.ouvert.set(false)' },
  template: `
    @if (panier.ouvert()) {
      <div class="voile" (click)="panier.ouvert.set(false)"></div>
      <aside class="panier" aria-label="Mon panier">
        <div class="rangee">
          <h2>Mon panier</h2>
          <button type="button" aria-label="Fermer" (click)="panier.ouvert.set(false)">✕</button>
        </div>
        @for (l of panier.lignes(); track l.produitId) {
          <div class="rangee">
            <span>{{ l.nomProduit }}<br /><strong>{{ l.prixUnitaire | number: '1.3-3' }} DT</strong></span>
            <span>
              <button type="button" aria-label="Moins" (click)="panier.quantite(l.produitId, l.quantite - 1)">−</button>
              {{ l.quantite }}
              <button type="button" aria-label="Plus" (click)="panier.quantite(l.produitId, l.quantite + 1)">+</button>
            </span>
          </div>
        } @empty {
          <p class="vide">Votre panier est vide.</p>
        }
        @if (panier.message()) { <p class="erreur" role="alert">{{ panier.message() }}</p> }
        @if (panier.lignes().length) {
          <div class="rangee"><span>Total</span><strong>{{ panier.total() | number: '1.3-3' }} DT</strong></div>
          <input aria-label="Adresse de livraison" placeholder="Adresse de livraison"
                 [value]="adresse()" (input)="adresse.set($any($event.target).value)" />
          <input aria-label="Nom du destinataire" placeholder="Nom du destinataire" maxlength="150"
                 [value]="nom()" (input)="nom.set($any($event.target).value)" />
          <input type="tel" aria-label="Téléphone du destinataire" placeholder="Téléphone (8 chiffres ou plus)" maxlength="20"
                 [value]="telephone()" (input)="telephone.set($any($event.target).value)" />
          <select #methode aria-label="Moyen de paiement">
            <option value="CARTE_BANCAIRE">Carte bancaire</option>
            <option value="E_DINAR">E-dinar</option>
            <option value="VIREMENT">Virement bancaire</option>
          </select>
          <button type="button" class="principal" [disabled]="!complet() || panier.envoi()"
                  (click)="panier.commander(adresse(), methode.value, nom().trim(), telephone().trim())">Valider la commande</button>
        }
      </aside>
    }
  `,
})
export class PanierLateral {
  protected readonly panier = inject(PanierService);
  protected readonly adresse = signal('');
  protected readonly nom = signal('');
  protected readonly telephone = signal('');
  // même format de téléphone que le service Commandes
  protected readonly complet = computed(
    () => !!this.adresse().trim() && !!this.nom().trim() && /^[0-9+ ]{8,20}$/.test(this.telephone().trim()),
  );
}
