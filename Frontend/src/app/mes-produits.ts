import { DecimalPipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';

import { API, Categorie, Produit, messageErreur } from './catalogue';

@Component({
  selector: 'app-mes-produits',
  imports: [DecimalPipe],
  template: `
    <h1>Mes produits</h1>
    @if (erreur()) { <p class="erreur" role="alert">{{ erreur() }}</p> }
    <p class="succes" role="status">{{ succes() }}</p>

    @if (stockBas().length) {
      <p class="alerte" role="status">
        Stock bas pour {{ stockBas().length }} produit(s) :
        @for (p of stockBas(); track p.id; let dernier = $last) {
          {{ p.nom }} ({{ p.quantiteDisponible }}){{ dernier ? '' : ', ' }}
        }
      </p>
    }

    <!-- le @for recree le formulaire quand on change de produit a modifier -->
    @for (p of [edition()]; track p) {
      <form #f (submit)="$event.preventDefault(); enregistrer(f)">
        <h2>{{ p ? 'Modifier « ' + p.nom + ' »' : 'Nouveau produit' }}</h2>
        <label>Nom <input name="nom" required maxlength="150" [value]="p?.nom ?? ''" /></label>
        <label>Prix (DT) <input name="prix" type="number" required min="0.001" step="0.001" [value]="p?.prix ?? ''" /></label>
        <label>Catégorie
          <select name="categorieId" required>
            @if (categories.hasValue()) {
              @for (c of categories.value(); track c.id) {
                <option [value]="c.id" [selected]="c.id === p?.categorieId">{{ c.nom }}</option>
              }
            }
          </select>
        </label>
        <label>Image (URL, facultatif) <input name="image" type="url" maxlength="255" [value]="p?.images?.[0] ?? ''" /></label>
        @if (!p) {
          <label>Quantité initiale <input name="quantiteInitiale" type="number" min="0" value="1" required /></label>
          <label>Seuil d'alerte <input name="seuilAlerte" type="number" min="0" value="2" required /></label>
        }
        <label class="large">Adresse de l'atelier (où le livreur prend le colis)
          <input name="adresseAtelier" required maxlength="255" [value]="p?.adresseAtelier ?? ''" />
        </label>
        <label class="large">Description <textarea name="description" maxlength="2000" [value]="p?.description ?? ''"></textarea></label>
        <div class="large">
          <button class="principal">{{ p ? 'Enregistrer' : 'Ajouter' }}</button>
          @if (p) { <button type="button" (click)="edition.set(null)">Annuler</button> }
        </div>
      </form>
    }

    <table>
      <thead><tr><th>Produit</th><th>Prix</th><th>Stock</th><th>Statut</th><th>Ajuster le stock</th><th>Actions</th></tr></thead>
      <tbody>
        @for (p of mesProduits.hasValue() ? mesProduits.value() : []; track p.id) {
          <tr>
            <td>{{ p.nom }}<br /><small>{{ p.categorieNom }}</small></td>
            <td>{{ p.prix | number: '1.3-3' }} DT</td>
            <td [class.rupture]="estBas(p)">
              {{ p.quantiteDisponible }}
              @if (estBas(p)) { <span class="badge rupture">Stock bas</span> }
            </td>
            <td>{{ p.statut === 'ACTIF' ? 'En vente' : 'Masqué' }}</td>
            <td>
              @if (p.statut === 'ACTIF') {
                <input #delta type="number" value="1" aria-label="Quantité" />
                <button type="button" (click)="ajuster(p, delta.valueAsNumber)">Ajouter</button>
                <button type="button" (click)="ajuster(p, -delta.valueAsNumber)">Enlever</button>
              }
            </td>
            <td>
              <button type="button" (click)="edition.set(p)">Modifier</button>
              @if (p.statut === 'ACTIF') {
                <button type="button" (click)="retirer(p)">Retirer</button>
              } @else {
                <button type="button" (click)="reactiver(p)">Réactiver</button>
              }
            </td>
          </tr>
        } @empty {
          <tr><td colspan="6">Aucun produit pour le moment.</td></tr>
        }
      </tbody>
    </table>
  `,
})
export class MesProduits {
  private readonly http = inject(HttpClient);
  protected readonly erreur = signal('');
  protected readonly succes = signal('');
  protected readonly edition = signal<Produit | null>(null);
  protected readonly categories = httpResource<Categorie[]>(() => `${API}/categories`);
  protected readonly mesProduits = httpResource<Produit[]>(() => `${API}/produits/mes-produits`);

  // meme regle que l'evenement stock.bas du service ; les produits masques ne comptent pas
  protected estBas(p: Produit) {
    return p.statut === 'ACTIF' && p.seuilAlerte !== null && p.quantiteDisponible < p.seuilAlerte;
  }

  protected readonly stockBas = computed(() =>
    this.mesProduits.hasValue() ? this.mesProduits.value().filter((p) => this.estBas(p)) : [],
  );

  protected enregistrer(form: HTMLFormElement) {
    const d = Object.fromEntries(new FormData(form)) as Record<string, string>;
    const p = this.edition();
    const commun = {
      nom: d['nom'],
      description: d['description'],
      prix: Number(d['prix']),
      categorieId: Number(d['categorieId']),
      adresseAtelier: d['adresseAtelier'].trim() || undefined,
      // on garde les images suivantes, le formulaire ne modifie que la premiere
      images: [d['image'], ...(p?.images.slice(1) ?? [])].filter(Boolean),
    };
    this.envoyer(
      p
        ? this.http.put(`${API}/produits/${p.id}`, { ...commun, statut: p.statut })
        : this.http.post(`${API}/produits`, {
            ...commun,
            quantiteInitiale: Number(d['quantiteInitiale']),
            seuilAlerte: Number(d['seuilAlerte']),
          }),
      p ? 'Produit modifié.' : 'Produit ajouté.',
      () => {
        this.edition.set(null);
        form.reset();
      },
    );
  }

  protected ajuster(p: Produit, quantite: number) {
    if (!Number.isInteger(quantite) || quantite === 0) return;
    this.envoyer(this.http.patch(`${API}/produits/${p.id}/stock`, { operation: 'AJUSTER', quantite }), 'Stock mis à jour.');
  }

  protected retirer(p: Produit) {
    if (confirm(`Retirer « ${p.nom} » de la boutique ?`)) {
      this.envoyer(this.http.delete(`${API}/produits/${p.id}`), 'Produit retiré de la vente.');
    }
  }

  protected reactiver(p: Produit) {
    const { nom, description, prix, categorieId, images } = p;
    this.envoyer(
      this.http.put(`${API}/produits/${p.id}`, { nom, description, prix, categorieId, images, statut: 'ACTIF' }),
      'Produit remis en vente.',
    );
  }

  private envoyer(requete: Observable<unknown>, message: string, apres?: () => void) {
    this.erreur.set('');
    this.succes.set('');
    requete.subscribe({
      next: () => {
        apres?.();
        this.succes.set(message);
        this.mesProduits.reload();
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
