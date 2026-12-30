// Tableau de bord des paiements : chiffres repris du front du service Paiement, graphiques en SVG et CSS
// Un client y voit ses paiements seulement : c'est le service qui filtre.
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import Keycloak from 'keycloak-js';

import { messageErreur } from './catalogue';
import { lireNoms } from './noms';
import { COULEURS, Facture, METHODES, STATUTS, Transaction, toutLire } from './transactions';

export type Periode = 'jour' | '7' | '14';
type Paiement = Pick<Transaction, 'montant' | 'statut' | 'methode' | 'dateCreation'>;
interface Barre {
  nom: string;
  valeur: number;
  couleur?: string;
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

/** Écart en % avec la période d'avant ; null s'il n'y a rien à comparer. */
export const variation = (actuel: number, avant: number) => (avant ? Math.round((1000 * (actuel - avant)) / avant) / 10 : null);

/** Courbe lissée dans un carré 100 × 100. Les points de contrôle restent à la hauteur des valeurs : elle ne passe jamais sous zéro. */
export function courbe(valeurs: number[], max = Math.max(1, ...valeurs)) {
  const pas = 100 / Math.max(1, valeurs.length - 1);
  const y = (v: number) => millimes(100 - (90 * v) / max);
  return valeurs
    .map((v, i) =>
      i === 0 ? `M0 ${y(v)}` : `C${millimes(pas * (i - 0.5))} ${y(valeurs[i - 1])} ${millimes(pas * (i - 0.5))} ${y(v)} ${millimes(pas * i)} ${y(v)}`,
    )
    .join(' ');
}

/** Le plus petit nombre « rond » qui contient la plus grande valeur : haut de l'axe. */
export function plafond(valeur: number) {
  if (valeur <= 0) return 1;
  const unite = 10 ** Math.floor(Math.log10(valeur));
  return [1, 2, 2.5, 5, 10].find((k) => k * unite >= valeur)! * unite;
}

const ICONES = {
  argent: 'M4 20V10m6 10V4m6 16v-7m4 7H2',
  liste: 'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6',
  moyenne: 'M3 17l6-6 4 4 8-8M15 7h6v6',
  jour: 'M4 6h16v15H4zM4 10h16M8 3v4m8-4v4',
};

@Component({
  selector: 'app-tableau-paiements',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <header class="tete">
      <div>
        <h1>{{ admin ? 'Tableau de bord des paiements' : 'Mes dépenses' }}</h1>
        <p>{{ admin ? 'Encaissements et moyens de paiement.' : 'Vos paiements, vos factures et vos remboursements.' }}</p>
      </div>
      <div class="boutons">
        <button type="button" (click)="charger()">Actualiser</button>
        <a class="noir" routerLink="/transactions">Voir les transactions</a>
      </div>
    </header>
    @if (erreur()) {
      <p class="erreur" role="alert">{{ erreur() }}</p>
    } @else if (resume(); as r) {
      <div class="chiffres">
        @for (c of cartes(); track c.titre; let premier = $first) {
          <article class="boite kpi" [class.sombre]="premier">
            <i class="icone"><svg viewBox="0 0 24 24" aria-hidden="true"><path [attr.d]="c.icone" /></svg></i>
            <span>{{ c.titre }}</span>
            <strong>{{ c.valeur | number: c.format }}{{ c.unite }}</strong>
            <svg class="mini" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
              <path [attr.d]="c.trace" />
            </svg>
            <small>
              @if (c.ecart !== null) {
                <b [class.baisse]="c.ecart < 0">{{ c.ecart < 0 ? '↓' : '↑' }} {{ abs(c.ecart) | number: '1.0-1' }} %</b> sur 7 jours
              } @else {
                {{ c.note }}
              }
            </small>
          </article>
        }
      </div>

      <div class="rang deux">
        <section class="boite">
          <div class="titre">
            <h2>Montants reçus <small>en DT, avant remboursements</small></h2>
            <div class="choix">
              @for (p of periodes; track p[0]) {
                <button type="button" [class.actif]="periode() === p[0]" [attr.aria-pressed]="periode() === p[0]" (click)="periode.set(p[0]); survol.set(null)">{{ p[1] }}</button>
              }
            </div>
          </div>
          @if (graphe(); as g) {
            <div class="graphe">
              <div class="axe"><span>{{ g.max | number: '1.0-0' }}</span><span>{{ g.max / 2 | number: '1.0-1' }}</span><span>0</span></div>
              <div class="trace" (mouseleave)="survol.set(null)">
                <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
                  <path class="aire" [attr.d]="g.aire" />
                  <path class="ligne-courbe" [attr.d]="g.ligne" />
                </svg>
                @for (p of g.points; track p.nom; let i = $index) {
                  <button type="button" class="zone" [style.left.%]="p.x" [style.width.%]="100 / g.points.length"
                    [attr.aria-label]="p.nom + ' : ' + p.valeur + ' DT'" (mouseenter)="survol.set(i)" (focus)="survol.set(i)"></button>
                }
                @if (g.vise; as v) {
                  <i class="repere" [style.left.%]="v.x" [style.top.%]="v.y"></i>
                  <span class="bulle" [style.left.%]="v.x" [style.top.%]="v.y" [style.translate]="'-' + v.x + '% -140%'">
                    <strong>{{ v.valeur | number: '1.0-3' }} DT</strong> {{ v.nom }}
                  </span>
                }
              </div>
            </div>
            <div class="abscisses">
              @for (p of g.points; track p.nom; let i = $index) {
                @if (i % g.saut === 0) { <span [style.left.%]="p.x" [style.translate]="'-' + p.x + '%'">{{ p.nom }}</span> }
              }
            </div>
          }
        </section>
        <section class="boite">
          <h2>Moyens de paiement</h2>
          <div class="donut">
            <div class="anneau" [style.background]="anneau()" role="img" aria-label="Répartition par moyen de paiement"></div>
            <p><strong>{{ r.nombre }}</strong><small>paiements</small></p>
          </div>
          @for (m of r.methodes; track m.nom; let i = $index) {
            <div class="rangee">
              <span><i class="point" [style.background]="teintes[i]"></i>{{ m.nom }}</span>
              <span>{{ m.valeur }} · {{ r.nombre ? (100 * m.valeur / r.nombre | number: '1.0-0') : 0 }} %</span>
            </div>
          }
        </section>
      </div>

      <div class="rang">
        <section class="boite">
          <h2>{{ admin ? '5 meilleurs clients' : 'Mes plus gros achats' }}</h2>
          @for (b of top(); track b.nom; let i = $index) {
            <div class="element">
              <i class="pastille-rang">{{ i + 1 }}</i>
              <div class="corps">
                <span>{{ admin ? noms.client(b.nom) : noms.commande(b.nom) }}</span>
                <div class="barre-fine"><div [style.width.%]="hauteur(b.valeur, top())"></div></div>
              </div>
              <strong>{{ b.valeur | number: '1.0-3' }} DT</strong>
            </div>
          } @empty {
            <p>Aucun paiement reçu.</p>
          }
        </section>
        <section class="boite">
          <div class="titre"><h2>Activité récente</h2><a routerLink="/transactions">Tout voir</a></div>
          @for (t of derniers(); track t.id) {
            <div class="element">
              <div class="corps">
                <a routerLink="/transactions" [queryParams]="{ paiement: t.id }">{{ noms.commande(t.commandeId) }}</a>
                <small>n° {{ t.commandeId }} · {{ t.dateCreation | date: 'dd/MM/yyyy HH:mm' }}</small>
              </div>
              <div class="droite">
                <strong>{{ t.montant | number: '1.3-3' }} DT</strong>
                <small><i class="point" [style.background]="couleurs[t.statut]"></i>{{ libelles[t.statut] }}</small>
              </div>
            </div>
          } @empty {
            <p>Aucune activité.</p>
          }
        </section>
        <section class="boite">
          <h2>Paiements par statut</h2>
          <p class="taux"><strong>{{ r.reussite === null ? '—' : r.reussite + ' %' }}</strong> de paiements acceptés, hors attente</p>
          @for (b of r.statuts; track b.nom) {
            <div class="element">
              <div class="corps">
                <span>{{ b.nom }}</span>
                <div class="barre-fine"><div [style.width.%]="hauteur(b.valeur, r.statuts)" [style.background]="b.couleur"></div></div>
              </div>
              <strong>{{ b.valeur }}</strong>
            </div>
          }
        </section>
      </div>

      <div class="rang">
        <section class="boite">
          <div class="titre"><h2>Dernières factures</h2><a routerLink="/mes-factures">Toutes les factures</a></div>
          @for (f of factures(); track f.id) {
            <div class="rangee"><span>{{ noms.commande(f.commandeId) }} <small>{{ f.numero }} · {{ f.dateEmission | date: 'dd/MM' }}</small></span><strong>{{ f.montantTTC | number: '1.3-3' }} DT</strong></div>
          } @empty {
            <p>Aucune facture.</p>
          }
        </section>
      </div>
    } @else {
      <p class="chargement">Chargement…</p>
    }
  `,
  styles: `
    .tete, .titre, .boutons, .element, .rangee { display: flex; align-items: center; gap: .75rem; }
    .tete, .titre, .rangee { justify-content: space-between; flex-wrap: wrap; }
    .tete { margin-bottom: 1.25rem; }
    .tete h1, .tete p { margin: 0; }
    .tete p, small { color: var(--doux); }
    .noir { padding: .5rem 1rem; border-radius: var(--rayon-petit); background: var(--texte); color: #fff; text-decoration: none; }
    .boite { min-width: 0; padding: 1.1rem; background: var(--surface); border: 1px solid var(--trait); border-radius: 18px; box-shadow: var(--ombre); }
    h2 { margin: 0 0 .5rem; font: 600 1rem/1.3 system-ui, sans-serif; }
    h2 small { display: block; font-weight: 400; }
    .chiffres, .rang { display: grid; gap: 1rem; margin-bottom: 1rem; }
    .chiffres { grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); }
    /* à côté du menu latéral, trois cartes laisseraient la quatrième seule */
    @media (min-width: 560px) and (max-width: 1220px) { .chiffres { grid-template-columns: 1fr 1fr; } }
    .rang { grid-template-columns: repeat(auto-fit, minmax(19rem, 1fr)); }
    .deux { grid-template-columns: minmax(0, 2fr) minmax(16rem, 1fr); align-items: stretch; }
    @media (max-width: 760px) { .deux { grid-template-columns: 1fr; } }
    .kpi { display: flex; flex-direction: column; gap: .2rem; font-variant-numeric: tabular-nums; }
    .kpi strong { font-size: 1.5rem; }
    .icone { display: grid; place-items: center; width: 2.25rem; height: 2.25rem; margin-bottom: .35rem; border-radius: 10px; background: var(--survol); }
    .icone svg { width: 1.2rem; height: 1.2rem; }
    path { fill: none; stroke: var(--terre); stroke-width: 2; vector-effect: non-scaling-stroke; stroke-linecap: round; stroke-linejoin: round; }
    .mini { width: 100%; height: 2rem; }
    .kpi b { color: #2f7d4f; }
    .kpi b.baisse { color: var(--alerte); }
    .sombre { background: var(--texte); border-color: var(--texte); color: #fff; }
    .sombre small { color: #cfc6bd; }
    .sombre .icone { background: #463c35; }
    .sombre path { stroke: #f0a070; }
    .sombre b { color: #8fd3a8; }
    .choix { display: flex; gap: .25rem; padding: .25rem; border-radius: 99px; background: var(--fond); }
    .choix button { border: 0; border-radius: 99px; background: none; font-size: .85rem; }
    .choix button.actif { background: var(--texte); }
    .graphe { display: flex; gap: .5rem; height: 14rem; margin-top: 2rem; font-size: .75rem; }
    .axe { display: flex; flex-direction: column; justify-content: space-between; margin-top: calc(1.4rem - .5em); color: var(--doux); text-align: right; min-width: 2.5rem; }
    .trace { position: relative; flex: 1; background: linear-gradient(var(--trait), var(--trait)) 0 10% / 100% 1px no-repeat, linear-gradient(var(--trait), var(--trait)) 0 55% / 100% 1px no-repeat; border-bottom: 1px solid var(--trait); }
    .trace svg { width: 100%; height: 100%; overflow: visible; }
    .trace .aire { stroke: none; fill: var(--terre); opacity: .1; }
    .zone { position: absolute; top: 0; bottom: 0; translate: -50%; padding: 0; border: 0; background: none; }
    .zone:hover:not(:disabled) { background: none; }
    .repere { position: absolute; width: .7rem; height: .7rem; translate: -50% -50%; border: 2px solid #fff; border-radius: 50%; background: var(--terre); pointer-events: none; }
    .bulle { position: absolute; padding: .3rem .6rem; border-radius: 8px; background: var(--texte); color: #fff; white-space: nowrap; pointer-events: none; }
    .abscisses { position: relative; height: 1.2rem; margin: .35rem 0 0 3rem; font-size: .75rem; color: var(--doux); }
    .abscisses span { position: absolute; white-space: nowrap; }
    .donut { display: grid; place-items: center; margin: .75rem 0; }
    .donut > * { grid-area: 1 / 1; }
    .anneau { width: 10rem; aspect-ratio: 1; border-radius: 50%; mask: radial-gradient(circle, transparent 62%, #000 63%); }
    .donut p { margin: 0; text-align: center; }
    .donut strong { display: block; font-size: 1.6rem; }
    .rangee, .element { padding: .45rem 0; border-top: 1px solid var(--trait); }
    .corps { display: flex; flex-direction: column; flex: 1; min-width: 0; }
    .element > strong, .droite { white-space: nowrap; text-align: right; }
    .droite strong, .droite small { display: block; }
    .pastille-rang { display: grid; place-items: center; width: 2rem; height: 2rem; border-radius: 50%; background: var(--survol); font-style: normal; font-weight: 600; }
    .barre-fine { height: .4rem; margin-top: .25rem; border-radius: 99px; background: var(--fond); }
    .barre-fine div { height: 100%; border-radius: 99px; background: var(--terre); }
    .taux strong { font-size: 1.6rem; }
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
  protected readonly survol = signal<number | null>(null);
  protected readonly abs = Math.abs;
  protected readonly erreur = signal('');
  private readonly paiements = signal<Transaction[] | null>(null);
  private readonly partiels = signal<{ montant: number }[]>([]);
  protected readonly factures = signal<Facture[]>([]);
  protected readonly noms = lireNoms();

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

  // les 4 cartes du haut : la mini-courbe montre 14 jours, l'écart compare les 7 derniers aux 7 d'avant
  protected readonly cartes = computed(() => {
    const r = this.resume();
    if (!r) return [];
    const tous = this.paiements() ?? [];
    const maintenant = new Date();
    const montants = activite(tous, '14', maintenant).map((j) => j.valeur);
    const jours = Array.from({ length: 14 }, (_, i) =>
      jour(new Date(maintenant.getFullYear(), maintenant.getMonth(), maintenant.getDate() - 13 + i)),
    );
    const nombres = jours.map((d) => tous.filter((p) => p.dateCreation.startsWith(d)).length);
    const recus = jours.map((d) => tous.filter((p) => recu(p) && p.dateCreation.startsWith(d)).length);
    const total = (l: number[]) => l.reduce((s, x) => s + x, 0);
    const moyenne = (debut: number) => total(montants.slice(debut, debut + 7)) / (total(recus.slice(debut, debut + 7)) || 1);
    const ecart = (l: number[]) => variation(total(l.slice(7)), total(l.slice(0, 7)));
    const carte = (titre: string, icone: string, valeur: number, format: string, unite: string, serie: number[], e: number | null, note: string) =>
      ({ titre, icone, valeur, format, unite, trace: courbe(serie), ecart: e, note });
    return [
      carte(this.admin ? 'Encaissé net' : 'Dépensé net', ICONES.argent, r.net, '1.3-3', ' DT', montants, ecart(montants), 'depuis le début'),
      carte('Paiements', ICONES.liste, r.nombre, '1.0-0', '', nombres, ecart(nombres), 'depuis le début'),
      carte('Montant moyen', ICONES.moyenne, r.moyen, '1.3-3', ' DT', montants.map((m, i) => m / (recus[i] || 1)),
        variation(moyenne(7), moyenne(0)), 'par paiement reçu'),
      carte('Aujourd’hui', ICONES.jour, r.montantDuJour, '1.3-3', ' DT', activite(tous, 'jour', maintenant).map((j) => j.valeur),
        null, `${r.nombreDuJour} paiement(s) · remboursé au total : ${r.rembourse.toFixed(3)} DT`),
    ];
  });

  protected readonly graphe = computed(() => {
    const serie = this.serie();
    const max = plafond(Math.max(...serie.map((x) => x.valeur)));
    const points = serie.map((x, i) => ({ ...x, x: (100 * i) / (serie.length - 1), y: 100 - (90 * x.valeur) / max }));
    const ligne = courbe(serie.map((x) => x.valeur), max);
    // sans survol, la bulle montre le plus gros montant de la période
    const plusGros = points.reduce((a, b) => (b.valeur > a.valeur ? b : a));
    const i = this.survol();
    const vise = i === null ? (plusGros.valeur ? plusGros : null) : points[i];
    return { max, points, ligne, aire: `${ligne} L100 100 L0 100Z`, vise, saut: serie.length > 14 ? 4 : serie.length > 7 ? 2 : 1 };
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
    this.noms.recharger();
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
}
