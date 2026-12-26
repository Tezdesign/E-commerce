import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import Keycloak from 'keycloak-js';
import { PRODUITS } from './produits';

export const keycloak = new Keycloak({ url: 'http://localhost:8180', realm: 'artisans', clientId: 'angular' });
const API = 'http://localhost:8093';
interface Ligne { produitId: number; nomProduit: string; prixUnitaire: number; quantite: number; }
interface Commande { id: number; statut: string; montantTotal: number; adresseLivraison: string; lignes: Ligne[]; }

@Component({ selector: 'app-root', imports: [FormsModule], templateUrl: './app.html' })
export class App {
  private http = inject(HttpClient);
  categories = ['Tout', ...new Set(PRODUITS.map(p => p.categorie))];
  etapes = ['Commandée', 'Payée', 'Livrée'];
  nom: string = keycloak.tokenParsed?.['given_name'] ?? '';
  categorie = signal('Tout');
  recherche = signal('');
  produits = computed(() => PRODUITS.filter(p =>
    (this.categorie() === 'Tout' || p.categorie === this.categorie()) &&
    p.nom.toLowerCase().includes(this.recherche().toLowerCase())));
  lignes = signal<Ligne[]>([]);
  commandes = signal<Commande[]>([]);
  total = computed(() => this.lignes().reduce((s, l) => s + l.prixUnitaire * l.quantite, 0));
  nombre = computed(() => this.lignes().reduce((s, l) => s + l.quantite, 0));
  panierOuvert = signal(false);
  message = signal('');
  adresse = ''; methode = 'CARTE';

  constructor() { this.charger(); }
  image(id: number) { return PRODUITS.find(p => p.id === id)?.image ?? PRODUITS[0].image; }
  rang(statut: string) { return statut === 'LIVREE' ? 2 : statut === 'PAYEE' ? 1 : 0; }

  private executer<T>(requete: Observable<T>, succes: (r: T) => void) {
    this.message.set('');
    requete.subscribe({ next: succes,
      error: (e: HttpErrorResponse) => this.message.set(e.error?.detail ?? 'Service indisponible, réessayez.') });
  }
  charger() {
    this.executer(this.http.get<{ lignes: Ligne[] }>(`${API}/paniers/me`), p => this.lignes.set(p.lignes));
    this.executer(this.http.get<{ content: Commande[] }>(`${API}/commandes?size=50&sort=id,desc`), p => this.commandes.set(p.content));
  }
  quantite(produitId: number, quantite: number) {
    const requete = quantite < 1
      ? this.http.delete(`${API}/paniers/me/lignes/${produitId}`)
      : this.http.post(`${API}/paniers/me/lignes`, { produitId, quantite });
    this.executer(requete, () => this.charger());
  }
  ajouter(id: number) {
    this.quantite(id, (this.lignes().find(l => l.produitId === id)?.quantite ?? 0) + 1);
    this.panierOuvert.set(true);
  }
  commander() {
    this.executer(this.http.post(`${API}/commandes`, { adresseLivraison: this.adresse, methodePaiement: this.methode }), () => {
      this.panierOuvert.set(false);
      this.charger();
      document.getElementById('commandes')?.scrollIntoView({ behavior: 'smooth' });
    });
  }
  annuler(id: number) { this.executer(this.http.post(`${API}/commandes/${id}/annulation`, {}), () => this.charger()); }
  aller(id: string) { document.getElementById(id)?.scrollIntoView({ behavior: 'smooth' }); }
  deconnecter() { keycloak.logout(); }
}
