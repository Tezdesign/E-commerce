// Tableau de bord des paiements : chiffres repris du front du service Paiement, graphiques en CSS
// Un client y voit ses paiements seulement : c'est le service qui filtre.
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';
import { COULEURS, Facture, METHODES, STATUTS, Transaction, toutLire } from './transactions';

export type Periode = 'jour' | '7' | '14';
type Paiement = Pick<Transaction, 'montant' | 'statut' | 'methode' | 'dateCreation'>;
interface Barre {
  nom: string;
  valeur: number;
  couleur?: string;
}
interface Sante {
  status: string;
  components?: Record<string, { status: string }>;
}

const millimes = (n: number) => Math.round(n * 1000) / 1000;
const somme = (l: { montant: number }[]) => millimes(l.reduce((s, x) => s + x.montant, 0));
const jour = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
// argent réellement reçu un jour, même rendu ensuite
const recu = (p: Paiement) => p.statut !== 'EN_ATTENTE' && p.statut !== 'REFUSEE';

/** `partiels` : remboursements des paiements « remboursés en partie » seulement. */
export function resumer(paiements: Paiement[], partiels: { montant: number }[], aujourdhui: Date) {
  const recus = paiements.filter(recu);
  const refuses = paiements.filter((p) => p.statut === 'REFUSEE').length;
  const rembourse = millimes(somme(recus.filter((p) => p.statut === 'REMBOURSEE')) + somme(partiels));
  const duJour = paiements.filter((p) => p.dateCreation.startsWith(jour(aujourdhui)));
  const compter = (noms: Record<string, string>, cle: 'statut' | 'methode'): Barre[] =>
    Object.entries(noms).map(([k, nom]) => ({
      nom,
      valeur: paiements.filter((p) => p[cle] === k).length,
      couleur: cle === 'statut' ? COULEURS[k] : undefined,
    }));
  return {
    nombre: paiements.length,
    net: millimes(somme(recus) - rembourse),
    rembourse,
    moyen: recus.length ? millimes(somme(recus) / recus.length) : 0,
    nombreDuJour: duJour.length,
    montantDuJour: somme(duJour.filter(recu)),
    reussite: recus.length + refuses ? Math.round((100 * recus.length) / (recus.length + refuses)) : null,
    statuts: compter(STATUTS, 'statut'),
    methodes: compter(METHODES, 'methode'),
  };
}

/** Montants reçus : heure par heure aujourd'hui, ou jour par jour. */
export function activite(paiements: Paiement[], periode: Periode, maintenant: Date) {
  const recus = paiements.filter(recu);
  const total = (debut: string) => somme(recus.filter((p) => p.dateCreation.startsWith(debut)));
  const deux = (n: number) => String(n).padStart(2, '0');
  if (periode === 'jour') {
    return Array.from({ length: 24 }, (_, h) => ({ nom: `${deux(h)} h`, valeur: total(`${jour(maintenant)}T${deux(h)}`) }));
  }
  const n = Number(periode);
  return Array.from({ length: n }, (_, i) => {
    const d = new Date(maintenant.getFullYear(), maintenant.getMonth(), maintenant.getDate() - (n - 1) + i);
    return { nom: `${deux(d.getDate())}/${deux(d.getMonth() + 1)}`, valeur: total(jour(d)) };
  });
}

/** Les cinq plus gros montants reçus, regroupés par client ou par commande. */
export function meilleurs(paiements: (Paiement & { clientId: string; commandeId: string })[], cle: 'clientId' | 'commandeId') {
  const totaux = new Map<string, number>();
  for (const p of paiements.filter(recu)) totaux.set(p[cle], millimes((totaux.get(p[cle]) ?? 0) + p.montant));
  return [...totaux]
    .sort((a, b) => b[1] - a[1])
    .slice(0, 5)
    .map(([nom, valeur]) => ({ nom, valeur }));
}

@Component({
  selector: 'app-tableau-paiements',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <h1>{{ admin ? 'Tableau de bord des paiements' : 'Mes dépenses' }}</h1>
    <div class="filtres">
      <button type="button" (click)="charger()">Actualiser</button>
      <a routerLink="/transactions">Voir les transactions</a>
    </div>
    @if (erreur()) {
      <p class="erreur" role="alert">{{ erreur() }}</p>
    } @else if (resume(); as r) {
      <div class="cases">
        <div class="case"><span>{{ admin ? 'Encaissé net' : 'Dépensé net' }}</span><strong>{{ r.net | number: '1.3-3' }} DT</strong></div>
        <div class="case"><span>Remboursé</span><strong>{{ r.rembourse | number: '1.3-3' }} DT</strong></div>
        <div class="case"><span>Paiements</span><strong>{{ r.nombre }}</strong></div>
        <div class="case"><span>Montant moyen</span><strong>{{ r.moyen | number: '1.3-3' }} DT</strong></div>
        <div class="case">
          <span>Aujourd’hui</span><strong>{{ r.montantDuJour | number: '1.3-3' }} DT</strong>
          <small>{{ r.nombreDuJour }} paiement(s)</small>
        </div>
      </div>

      <section class="carte graphe">
        <h2>Montants reçus (DT, avant remboursements)</h2>
        <div class="filtres">
          @for (p of periodes; track p[0]) {
            <button type="button" [class.actif]="periode() === p[0]" [attr.aria-pressed]="periode() === p[0]" (click)="periode.set(p[0])">{{ p[1] }}</button>
          }
        </div>
        <div class="colonnes">
          @for (j of serie(); track j.nom) {
            <div class="colonne" [title]="j.nom + ' : ' + (j.valeur | number: '1.3-3') + ' DT'">
              <div class="zone">
                @if (j.valeur && periode() !== 'jour') { <small>{{ j.valeur | number: '1.0-3' }}</small> }
                <div class="mesure" [style.height.%]="hauteur(j.valeur, serie())"></div>
              </div>
              <small>{{ periode() === 'jour' && !$even ? '' : j.nom }}</small>
            </div>
          }
        </div>
      </section>

      <div class="grille">
        <section class="carte graphe">
          <h2>Paiements par statut</h2>
          @for (b of r.statuts; track b.nom) {
            <div class="ligne" [title]="b.nom + ' : ' + b.valeur">
              <span>{{ b.nom }}</span>
              <div><div class="mesure" [style.width.%]="hauteur(b.valeur, r.statuts)" [style.background]="b.couleur"></div></div>
              <strong>{{ b.valeur }}</strong>
            </div>
          }
        </section>
        <section class="carte graphe">
          <h2>Moyens de paiement</h2>
          <div class="anneau" [style.background]="anneau()" role="img" aria-label="Répartition par moyen de paiement"></div>
          @for (m of r.methodes; track m.nom; let i = $index) {
            <p><i class="point" [style.background]="teintes[i]"></i>{{ m.nom }} : {{ m.valeur }}</p>
          }
        </section>
        <section class="carte graphe">
          <h2>Taux de réussite</h2>
          <div class="jauge" [style.--p]="r.reussite ?? 0"></div>
          <strong class="taux">{{ r.reussite === null ? '—' : r.reussite + ' %' }}</strong>
          <small>paiements acceptés, hors attente</small>
        </section>
        <section class="carte graphe">
          <h2>{{ admin ? '5 meilleurs clients' : 'Mes plus gros achats' }}</h2>
          @for (b of top(); track b.nom) {
            <div class="ligne">
              <span [title]="b.nom">{{ admin ? b.nom.slice(0, 8) : 'Commande n° ' + b.nom }}</span>
              <div><div class="mesure" [style.width.%]="hauteur(b.valeur, top())"></div></div>
              <strong>{{ b.valeur | number: '1.0-3' }}</strong>
            </div>
          } @empty {
            <p>Aucun paiement reçu.</p>
          }
        </section>
        <section class="carte graphe">
          <h2>Activité récente</h2>
          @for (t of derniers(); track t.id) {
            <p>
              <i class="point" [style.background]="couleurs[t.statut]"></i>
              <a routerLink="/transactions" [queryParams]="{ paiement: t.id }">Commande n° {{ t.commandeId }}</a> :
              {{ t.montant | number: '1.3-3' }} DT, {{ libelles[t.statut] }}<br />
              <small>{{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }}</small>
            </p>
          } @empty {
            <p>Aucune activité.</p>
          }
        </section>
        <section class="carte graphe">
          <h2>Dernières factures</h2>
          @for (f of factures(); track f.id) {
            <p>{{ f.numero }} : {{ f.montantTTC | number: '1.3-3' }} DT <small>({{ f.dateEmission | date: 'dd/MM' }})</small></p>
          } @empty {
            <p>Aucune facture.</p>
          }
          <a routerLink="/mes-factures">Toutes les factures</a>
        </section>
        @if (admin) {
          <section class="carte graphe">
            <h2>État des services</h2>
            @for (s of services(); track s.nom) {
              <p><i class="point" [style.background]="s.etat === 'UP' ? '#2f7d4f' : '#b3261e'"></i>{{ s.nom }} : {{ s.etat }}</p>
            }
          </section>
        }
      </div>
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
  styles: `
    .grille { align-items: start; }
    .graphe { align-items: stretch; margin-bottom: 1.25rem; }
    .grille .graphe { margin: 0; }
    .colonnes { display: flex; gap: 2px; }
    .colonne { flex: 1; min-width: 0; text-align: center; white-space: nowrap; }
    .zone { height: 10rem; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; border-bottom: 1px solid var(--trait); }
    .colonne .mesure { width: min(2rem, 70%); border-radius: 4px 4px 0 0; }
    .mesure { background: var(--terre); }
    .ligne { display: grid; grid-template-columns: 7rem 1fr 3.5rem; align-items: center; gap: .5rem; padding: .2rem 0; }
    .ligne .mesure { height: .75rem; border-radius: 0 4px 4px 0; }
    .ligne strong { text-align: right; }
    .anneau { width: 9rem; aspect-ratio: 1; align-self: center; border-radius: 50%; mask: radial-gradient(circle, transparent 55%, #000 56%); }
    .jauge {
      width: 10rem; height: 5rem; align-self: center; border-radius: 5rem 5rem 0 0;
      background: conic-gradient(from 270deg at 50% 100%, var(--terre) calc(var(--p) * 1.8deg), var(--trait) 0);
      mask: radial-gradient(circle at 50% 100%, transparent 3rem, #000 calc(3rem + 1px));
    }
    .taux { text-align: center; font-size: 1.6rem; }
    .graphe small { text-align: center; }
  `,
})
export class TableauPaiements {
  private readonly http = inject(HttpClient);
  protected readonly admin = inject(Keycloak).hasRealmRole('ADMIN');
  protected readonly couleurs = COULEURS;
  protected readonly libelles = STATUTS;
  protected readonly teintes = ['var(--terre)', '#1f5f8b', '#2f7d4f'];
  protected readonly periodes: [Periode, string][] = [['jour', 'Aujourd’hui'], ['7', '7 jours'], ['14', '14 jours']];
  protected readonly periode = signal<Periode>('7');
  protected readonly erreur = signal('');
  private readonly paiements = signal<Transaction[] | null>(null);
  private readonly partiels = signal<{ montant: number }[]>([]);
  protected readonly factures = signal<Facture[]>([]);
  protected readonly services = signal<{ nom: string; etat: string }[]>([]);

  protected readonly resume = computed(() => {
    const p = this.paiements();
    return p && resumer(p, this.partiels(), new Date());
  });
  protected readonly serie = computed(() => activite(this.paiements() ?? [], this.periode(), new Date()));
  protected readonly top = computed(() => meilleurs(this.paiements() ?? [], this.admin ? 'clientId' : 'commandeId'));
  protected readonly derniers = computed(() => [...(this.paiements() ?? [])].sort((a, b) => b.id - a.id).slice(0, 6));
  protected readonly anneau = computed(() => {
    const parts = this.resume()?.methodes ?? [];
    const total = parts.reduce((s, x) => s + x.valeur, 0);
    if (!total) return 'var(--trait)';
    let fin = 0;
    const tranches = parts.map((x, i) => `${this.teintes[i]} ${fin}% ${(fin += (100 * x.valeur) / total)}%`);
    return `conic-gradient(${tranches.join(', ')})`;
  });

  constructor() {
    this.charger();
  }

  protected hauteur(valeur: number, serie: { valeur: number }[]) {
    // 85 % au plus : la valeur écrite au-dessus de la colonne doit tenir
    return (85 * valeur) / Math.max(1, ...serie.map((x) => x.valeur));
  }

  protected async charger() {
    this.erreur.set('');
    if (this.admin) this.sonder();
    firstValueFrom(this.http.get<Facture[]>('/factures')).then(
      (f) => this.factures.set([...f].sort((a, b) => b.id - a.id).slice(0, 5)),
      () => this.factures.set([]),
    );
    try {
      const tous = await toutLire(this.http);
      const partiels = await Promise.all(
        tous
          .filter((t) => t.statut === 'REMBOURSEE_PARTIELLEMENT')
          .map((t) => firstValueFrom(this.http.get<{ montant: number }[]>(`/paiements/${t.id}/remboursements`))),
      );
      this.partiels.set(partiels.flat());
      this.paiements.set(tous);
      // si tout date d'aujourd'hui, la vue par heure est plus parlante
      const aujourdhui = jour(new Date());
      if (tous.length && tous.every((t) => t.dateCreation.startsWith(aujourdhui))) this.periode.set('jour');
    } catch (e) {
      this.erreur.set(messageErreur(e as Parameters<typeof messageErreur>[0]));
    }
  }

  // Actuator répond 503 quand un service est DOWN : le corps contient quand même le détail
  private async sonder() {
    const lire = (url: string) =>
      firstValueFrom(this.http.get<Sante>(url)).catch((e: HttpErrorResponse): Sante =>
        e.error?.status ? e.error : { status: 'DOWN' },
      );
    const [gateway, paiement] = await Promise.all([lire('/sante/gateway'), lire('/sante/paiement')]);
    this.services.set([
      { nom: 'API Gateway', etat: gateway.status },
      { nom: 'Service Paiement', etat: paiement.status },
      { nom: 'Banque (simulée)', etat: paiement.components?.['passerelle']?.status ?? 'inconnu' },
      { nom: 'Base de données', etat: paiement.components?.['db']?.status ?? 'inconnu' },
    ]);
  }
}
