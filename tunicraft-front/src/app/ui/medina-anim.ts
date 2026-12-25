import { AfterViewInit, Component, ElementRef, NgZone, OnDestroy, inject, signal, viewChild } from '@angular/core';

/**
 * Animation pixel-art de la page de connexion (canvas, sans librairie) :
 *  1. une medina tunisienne se construit pixel par pixel (maisons de Sidi Bou Said, souk, poteries) ;
 *  2. les lumieres s'allument, puis la scene s'effondre en poussiere bleue et terre cuite ;
 *  3. la poussiere se rassemble en « TC », puis en « TuniCraft » ;
 *  4. une loupe balaie le logo, le slogan apparait, et la boucle recommence.
 */

const COLS = 160;
const ROWS = 84;
const SOL = 72; // premiere ligne du sol

// Palette (index -> couleur). Les paires « clair / sombre » donnent l'effet de briques.
const PALETTE = [
  '#eef2f6', // 0 mur blanc
  '#cfd9e4', // 1 mur ombre
  '#1d64a0', // 2 bleu Sidi Bou Said
  '#154b79', // 3 bleu sombre
  '#c2553a', // 4 terre cuite
  '#9c3f2a', // 5 terre cuite sombre
  '#d9c3a0', // 6 sable
  '#bfa67f', // 7 sable sombre
  '#e0a030', // 8 ocre / auvent
  '#d94a8c', // 9 bougainvillier
  '#2f9d6a', // 10 vert
  '#ffd27a', // 11 fenetre allumee
  '#f4f7fb', // 12 lettres blanches
  '#c9d6e3', // 13 lettres blanches (brique)
  '#e47a59', // 14 lettres terre cuite
  '#b85a40', // 15 lettres terre cuite (brique)
];
const FENETRE = 2; // les fenetres bleues s'allument (index 11)

interface Cible {
  x: number;
  y: number;
  c: number;
}

const ease = (t: number) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);
const easeIn = (t: number) => t * t * t;
const clamp = (t: number) => Math.max(0, Math.min(1, t));

// ------------------------------------------------------------------ Scene (grille 160 x 84)

function dessinerScene(): { cibles: Cible[]; fenetres: Set<number> } {
  const g = new Map<number, number>(); // (y*COLS+x) -> couleur
  const fenetres = new Set<number>();
  const px = (x: number, y: number, c: number) => {
    if (x >= 0 && x < COLS && y >= 0 && y < ROWS) g.set(y * COLS + x, c);
  };
  const rect = (x: number, y: number, w: number, h: number, c: number) => {
    for (let i = x; i < x + w; i++) for (let j = y; j < y + h; j++) px(i, j, c);
  };
  const fenetre = (x: number, y: number, w: number, h: number) => {
    rect(x, y, w, h, FENETRE);
    for (let i = x; i < x + w; i++) for (let j = y; j < y + h; j++) fenetres.add(j * COLS + i);
  };
  const dome = (cx: number, base: number, r: number, c: number) => {
    for (let x = -r; x <= r; x++) {
      const h = Math.round(Math.sqrt(r * r - x * x) * 0.9);
      for (let y = 0; y <= h; y++) px(cx + x, base - y, x > r / 3 ? (c === 2 ? 3 : 1) : c);
    }
  };
  const arche = (x: number, base: number, w: number, h: number, c: number) => {
    rect(x, base - h + Math.ceil(w / 2), w, h - Math.ceil(w / 2), c);
    const r = w / 2;
    for (let i = 0; i < w; i++) {
      const dx = i - r + 0.5;
      const hh = Math.round(Math.sqrt(Math.max(0, r * r - dx * dx)));
      for (let j = 0; j < hh; j++) px(x + i, base - h + Math.ceil(w / 2) - 1 - j, c);
    }
  };
  const mur = (x: number, y: number, w: number, h: number) => {
    rect(x, y, w, h, 0);
    rect(x + w - 3, y, 3, h, 1); // cote a l'ombre
    rect(x - 1, y - 1, w + 2, 1, 1); // corniche
  };

  // Maison 1 : porte bleue en arche, deux fenetres
  mur(4, 40, 27, SOL - 40);
  arche(13, SOL, 8, 14, 2);
  fenetre(7, 46, 4, 5);
  fenetre(23, 46, 4, 5);
  rect(6, 52, 7, 1, 3);
  rect(22, 52, 7, 1, 3);

  // Maison 2 a coupole bleue
  mur(33, 48, 24, SOL - 48);
  dome(45, 47, 9, 2);
  rect(44, 33, 2, 5, 0); // lanterne de coupole
  fenetre(37, 54, 4, 6);
  fenetre(49, 54, 4, 6);
  arche(42, SOL, 6, 10, 3);

  // Tour
  mur(60, 20, 10, SOL - 20);
  rect(59, 26, 12, 2, 2);
  dome(65, 19, 5, 2);
  fenetre(63, 31, 4, 5);
  fenetre(63, 42, 4, 5);
  fenetre(63, 53, 4, 5);

  // Maison 3 a arcades et moucharabieh
  mur(73, 38, 28, SOL - 38);
  rect(78, 44, 18, 8, 3);
  for (let i = 79; i < 95; i += 2) for (let j = 45; j < 51; j += 2) px(i, j, 2);
  for (const ax of [76, 85, 94]) arche(ax, SOL, 6, 12, 2);
  rect(73, 37, 28, 1, 2);

  // Etal du souk : auvent raye, tapis, etageres de poteries
  rect(104, 54, 26, SOL - 54, 1);
  for (let i = 102; i < 132; i++) for (let j = 50; j < 55; j++) px(i, j, Math.floor((i - 102) / 3) % 2 ? 0 : 8);
  for (let i = 102; i < 132; i += 3) px(i + 1, 55, 8);
  // tapis suspendus
  const tapis = [[106, 4, 5, 2], [112, 2, 4, 5]];
  tapis.forEach(([x, a, b, c]) => {
    for (let j = 57; j < 69; j++) for (let i = x; i < x + 5; i++) px(i, j, (j + i) % 4 === 0 ? c : j % 3 === 0 ? b : a);
  });
  // etageres et poteries
  rect(119, 61, 10, 1, 7);
  rect(119, 66, 10, 1, 7);
  for (const x of [120, 124]) {
    rect(x, 58, 3, 3, 4);
    px(x + 1, 57, 5);
  }
  for (const x of [119, 122, 125]) {
    rect(x, 63, 3, 3, 5);
    px(x + 1, 62, 4);
  }

  // Maison 4 avec bougainvillier
  mur(133, 44, 24, SOL - 44);
  arche(142, SOL, 7, 13, 2);
  fenetre(136, 50, 4, 5);
  fenetre(150, 50, 4, 5);
  for (let k = 0; k < 70; k++) {
    const a = Math.random() * Math.PI;
    const r = Math.random() * 7;
    px(Math.round(136 + Math.cos(a) * r * 1.6), Math.round(44 - Math.sin(a) * r * 0.8 + 2), Math.random() < 0.8 ? 9 : 10);
  }

  // Poteries devant l'etal et palmier en pot
  for (const x of [96, 100, 133]) {
    rect(x, SOL - 5, 3, 5, 4);
    rect(x - 1, SOL - 4, 5, 3, 4);
    px(x + 1, SOL - 6, 5);
  }
  rect(30, SOL - 4, 4, 4, 5);
  rect(31, SOL - 12, 2, 8, 7);
  for (let i = -5; i <= 5; i++) px(32 + i, SOL - 13 + Math.abs(i) / 2, 10);

  // Sol de sable
  for (let x = 0; x < COLS; x++) for (let y = SOL; y < ROWS; y++) px(x, y, (x * 7 + y * 13) % 11 === 0 ? 7 : 6);

  const cibles: Cible[] = [];
  g.forEach((c, k) => cibles.push({ x: k % COLS, y: Math.floor(k / COLS), c }));
  return { cibles, fenetres };
}

/** Pixels d'un texte, rendu sur une petite grille ; couleurs par segment, avec motif de briques */
function pixelsTexte(segments: { texte: string; clair: number; brique: number }[], taillePx: number): Cible[] {
  const cv = document.createElement('canvas');
  cv.width = COLS;
  cv.height = ROWS;
  const ctx = cv.getContext('2d')!;
  const police = (t: number) => `800 ${t}px "Plus Jakarta Sans Variable", "Plus Jakarta Sans", "Segoe UI", sans-serif`;
  let taille = taillePx;
  ctx.font = police(taille);
  const largeur = () => segments.reduce((s, sg) => s + ctx.measureText(sg.texte).width, 0);
  while (largeur() > COLS - 12 && taille > 8) ctx.font = police(--taille);
  let x = Math.round((COLS - largeur()) / 2);
  const resultat: Cible[] = [];
  const yBase = Math.round(ROWS / 2 + taille * 0.36) - 4;
  for (const sg of segments) {
    ctx.clearRect(0, 0, COLS, ROWS);
    ctx.fillStyle = '#000';
    ctx.textBaseline = 'alphabetic';
    ctx.font = police(taille);
    ctx.fillText(sg.texte, x, yBase);
    const d = ctx.getImageData(0, 0, COLS, ROWS).data;
    for (let j = 0; j < ROWS; j++) {
      for (let i = 0; i < COLS; i++) {
        if (d[(j * COLS + i) * 4 + 3] > 110) {
          const brique = j % 3 === 0 || (i + (Math.floor(j / 3) % 2) * 3) % 6 === 0;
          resultat.push({ x: i, y: j, c: brique ? sg.brique : sg.clair });
        }
      }
    }
    x += ctx.measureText(sg.texte).width;
  }
  return resultat;
}

@Component({
  selector: 'app-medina-anim',
  template: `
    <div class="medina">
      <canvas #cv aria-label="Animation TuniCraft : la médina se construit, puis devient le logo"></canvas>
      <p class="medina-tag" [class.visible]="slogan()">Vos paiements, vos factures et vos remboursements, au même endroit.</p>
    </div>
  `,
})
export class MedinaAnim implements AfterViewInit, OnDestroy {
  private zone = inject(NgZone);
  private cv = viewChild.required<ElementRef<HTMLCanvasElement>>('cv');
  slogan = signal(false);

  private ctx!: CanvasRenderingContext2D;
  private frame = 0;
  private obs?: ResizeObserver;
  private t0 = 0;
  private pas = 4; // taille d'un pixel de la grille, en pixels ecran

  // Particules (tableaux types pour la vitesse)
  private n = 0;
  private x!: Float32Array;
  private y!: Float32Array;
  private sx!: Float32Array; // depart de la transition en cours
  private sy!: Float32Array;
  private tx!: Float32Array; // arrivee
  private ty!: Float32Array;
  private couleur!: Uint8Array;
  private couleurCible!: Uint8Array;
  private alpha!: Float32Array;
  private alphaCible!: Float32Array;
  private delai!: Float32Array;
  private fen!: Uint8Array; // 1 = pixel de fenetre

  private scene: Cible[] = [];
  private tc: Cible[] = [];
  private logo: Cible[] = [];
  private fenetres = new Set<number>();
  private etoiles: { x: number; y: number; p: number }[] = [];
  private horizon: number[] = [];
  private bordure: number[] = [];
  private phase = -1;
  private reduit = false;

  // Chronologie (ms) — boucle de 22 s
  private readonly T = { construit: 4200, allume: 6200, effondre: 8400, tc: 11000, tient: 12600, logo: 14800, loupe: 15400, finLoupe: 19400, fin: 21000, boucle: 22000 };

  async ngAfterViewInit(): Promise<void> {
    const canvas = this.cv().nativeElement;
    this.ctx = canvas.getContext('2d')!;
    this.reduit = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
    try {
      await document.fonts.load('800 24px "Plus Jakarta Sans Variable"');
    } catch {
      /* police de secours */
    }

    const sc = dessinerScene();
    this.scene = sc.cibles;
    this.fenetres = sc.fenetres;
    this.tc = pixelsTexte([{ texte: 'T', clair: 12, brique: 13 }, { texte: 'C', clair: 14, brique: 15 }], 70);
    this.logo = pixelsTexte([{ texte: 'Tuni', clair: 12, brique: 13 }, { texte: 'Craft', clair: 14, brique: 15 }], 34);

    this.n = Math.max(this.scene.length, this.tc.length, this.logo.length);
    const f32 = () => new Float32Array(this.n);
    [this.x, this.y, this.sx, this.sy, this.tx, this.ty, this.alpha, this.alphaCible, this.delai] = [f32(), f32(), f32(), f32(), f32(), f32(), f32(), f32(), f32()];
    this.couleur = new Uint8Array(this.n);
    this.couleurCible = new Uint8Array(this.n);
    this.fen = new Uint8Array(this.n);

    this.etoiles = Array.from({ length: 70 }, () => ({ x: Math.floor(Math.random() * COLS), y: Math.floor(Math.random() * 34), p: Math.random() * Math.PI * 2 }));
    this.horizon = Array.from({ length: COLS }, (_, i) => 18 + Math.round(8 * Math.sin(i / 9) + 6 * Math.sin(i / 3.7) + (i % 11 < 5 ? 6 : 0)));
    this.bordure = Array.from({ length: COLS }, () => 2 + Math.floor(Math.random() * 6));

    this.redimensionner();
    this.obs = new ResizeObserver(() => this.redimensionner());
    this.obs.observe(canvas.parentElement!);

    // Hors de la zone Angular : 60 images/s sans declencher la detection de changements
    this.zone.runOutsideAngular(() => {
      this.t0 = performance.now();
      const boucle = (now: number) => {
        this.dessiner(this.reduit ? this.T.finLoupe + 100 : (now - this.t0) % this.T.boucle);
        this.frame = requestAnimationFrame(boucle);
      };
      this.frame = requestAnimationFrame(boucle);
    });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.frame);
    this.obs?.disconnect();
  }

  private redimensionner(): void {
    const canvas = this.cv().nativeElement;
    const largeur = canvas.parentElement!.clientWidth;
    this.pas = Math.max(2, Math.floor(largeur / COLS));
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    canvas.width = COLS * this.pas * dpr;
    canvas.height = ROWS * this.pas * dpr;
    canvas.style.width = `${COLS * this.pas}px`;
    canvas.style.height = `${ROWS * this.pas}px`;
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    this.ctx.imageSmoothingEnabled = false;
  }

  /** Prepare une transition : chaque particule part de sa position actuelle vers une nouvelle cible */
  private viser(cibles: Cible[], etalement: number): void {
    // Particules et cibles triees de gauche a droite : les trajets restent courts et lisibles
    const idx = Array.from({ length: this.n }, (_, i) => i).sort((a, b) => this.x[a] - this.x[b] || Math.random() - 0.5);
    const tri = [...cibles].sort((a, b) => a.x - b.x || a.y - b.y);
    const len = tri.length;
    idx.forEach((i, k) => {
      this.sx[i] = this.x[i];
      this.sy[i] = this.y[i];
      const ti = Math.floor((k * len) / this.n);
      // une seule particule active par cible ; les doublons rejoignent la cible en s'effacant
      const actif = k === 0 || Math.floor(((k - 1) * len) / this.n) !== ti;
      const c = tri[ti];
      this.tx[i] = c.x;
      this.ty[i] = c.y;
      this.couleurCible[i] = c.c;
      this.alphaCible[i] = actif ? 1 : 0;
      this.delai[i] = (c.x / COLS) * etalement + Math.random() * 0.12;
    });
  }

  private entrerPhase(p: number): void {
    this.phase = p;
    if (p === 0) {
      // Construction : les particules prennent la place des pixels de la scene, de bas en haut
      this.slogan.set(false);
      for (let i = 0; i < this.n; i++) {
        const c = this.scene[i % this.scene.length];
        const visible = i < this.scene.length;
        this.tx[i] = this.x[i] = c.x;
        this.ty[i] = this.y[i] = c.y;
        this.couleur[i] = this.couleurCible[i] = c.c;
        this.alpha[i] = 0;
        this.alphaCible[i] = visible ? 1 : 0;
        this.fen[i] = visible && this.fenetres.has(c.y * COLS + c.x) ? 1 : 0;
        this.delai[i] = (1 - c.y / ROWS) * 0.85 + Math.random() * 0.15;
      }
    } else if (p === 2) {
      // Effondrement : 40 % des pixels tombent et forment des tas de poussiere, le reste s'evapore
      const tas = new Array(COLS).fill(0);
      const ordre = Array.from({ length: this.n }, (_, i) => i).sort((a, b) => this.ty[b] - this.ty[a]);
      for (const i of ordre) {
        this.sx[i] = this.x[i];
        this.sy[i] = this.y[i];
        const garde = this.alpha[i] > 0.5 && Math.random() < 0.4;
        if (garde) {
          const col = Math.max(0, Math.min(COLS - 1, Math.round(this.x[i] + (Math.random() - 0.5) * 6)));
          this.tx[i] = col;
          this.ty[i] = ROWS - 1 - tas[col]++ * 0.55;
          this.alphaCible[i] = 1;
          // la poussiere prend les couleurs bleu / terre cuite
          this.couleurCible[i] = [2, 3, 4, 5, 2, 4][Math.floor(Math.random() * 6)];
        } else {
          this.tx[i] = this.x[i] + (Math.random() - 0.5) * 8;
          this.ty[i] = this.y[i] + 10 + Math.random() * 20;
          this.alphaCible[i] = 0;
          this.couleurCible[i] = this.couleur[i];
        }
        this.delai[i] = (this.y[i] / ROWS) * 0.35 + Math.random() * 0.25;
        this.fen[i] = 0;
      }
    } else if (p === 3) {
      this.viser(this.tc, 0.5);
    } else if (p === 5) {
      this.viser(this.logo, 0.45);
    } else if (p === 6) {
      this.zone.run(() => this.slogan.set(true));
    } else if (p === 8) {
      this.zone.run(() => this.slogan.set(false));
    }
  }

  private dessiner(t: number): void {
    const T = this.T;
    const phase =
      t < T.construit ? 0 : t < T.allume ? 1 : t < T.effondre ? 2 : t < T.tc ? 3 : t < T.tient ? 4 : t < T.logo ? 5 : t < T.fin ? 6 : 8;
    if (phase !== this.phase) {
      // On passe par toutes les phases intermediaires (rattrapage si l'onglet etait cache)
      if (phase < this.phase || this.phase === -1) this.entrerPhase(0);
      for (let p = this.phase + 1; p <= phase; p++) if ([0, 2, 3, 5, 6, 8].includes(p)) this.entrerPhase(p);
      this.phase = phase;
    }

    const ctx = this.ctx;
    const s = this.pas;
    const W = COLS * s;
    const H = ROWS * s;

    // ---- Ciel en degrade par bandes (style pixel)
    const bandes = 14;
    for (let b = 0; b < bandes; b++) {
      const k = b / (bandes - 1);
      const r = Math.round(10 + k * 38);
      const g = Math.round(36 + k * 70);
      const bl = Math.round(64 + k * 90);
      ctx.fillStyle = `rgb(${r},${g},${bl})`;
      ctx.fillRect(0, Math.floor((b * H) / bandes), W, Math.ceil(H / bandes) + 1);
    }
    // etoiles scintillantes
    for (const e of this.etoiles) {
      const a = 0.35 + 0.65 * Math.abs(Math.sin(t / 700 + e.p));
      ctx.fillStyle = `rgba(255,255,255,${a.toFixed(2)})`;
      ctx.fillRect(e.x * s, e.y * s, s, s);
    }
    // silhouette lointaine (s'efface pendant l'effondrement)
    const aHorizon = phase <= 1 ? clamp(t / 1200) : phase === 2 ? 1 - clamp((t - T.allume) / 1200) : phase >= 6 ? 0.35 * clamp((t - T.logo) / 1500) : 0;
    if (aHorizon > 0) {
      ctx.fillStyle = `rgba(52,96,140,${(aHorizon * 0.8).toFixed(2)})`;
      for (let i = 0; i < COLS; i++) {
        const h = this.horizon[i];
        ctx.fillRect(i * s, (SOL - h) * s, s, h * s);
      }
    }

    // ---- Particules
    const allume = phase === 1 ? clamp((t - T.construit) / 1400) : phase === 2 ? 1 : 0;
    const dureePhase =
      phase === 0 ? T.construit : phase === 2 ? T.effondre - T.allume : phase === 3 ? T.tc - T.effondre : phase === 5 ? T.logo - T.tient : 1;
    const debutPhase = phase === 0 ? 0 : phase === 2 ? T.allume : phase === 3 ? T.effondre : phase === 5 ? T.tient : 0;
    const prog = clamp((t - debutPhase) / dureePhase);

    let derniere = -1;
    for (let i = 0; i < this.n; i++) {
      let a = this.alpha[i];
      let c = this.couleur[i];
      if (phase === 0) {
        const local = clamp((prog - this.delai[i] * 0.75) / 0.25);
        a = local * this.alphaCible[i];
        this.x[i] = this.tx[i];
        this.y[i] = this.ty[i] - (1 - ease(local)) * 5;
        if (local >= 1) this.alpha[i] = this.alphaCible[i];
      } else if (phase === 2 || phase === 3 || phase === 5) {
        const local = clamp((prog - this.delai[i] * 0.6) / 0.4);
        const e = phase === 2 ? easeIn(local) : ease(local);
        this.x[i] = this.sx[i] + (this.tx[i] - this.sx[i]) * e;
        // petite courbe en cloche : les particules « sautent » vers leur cible
        const saut = phase === 2 ? 0 : Math.sin(local * Math.PI) * 6;
        this.y[i] = this.sy[i] + (this.ty[i] - this.sy[i]) * e - saut;
        a = this.alpha[i] + (this.alphaCible[i] - this.alpha[i]) * local;
        if (local > 0.5) c = this.couleurCible[i];
        if (local >= 1) {
          this.alpha[i] = this.alphaCible[i];
          this.couleur[i] = this.couleurCible[i];
        }
      } else if (phase === 8) {
        a = this.alpha[i] * (1 - clamp((t - T.fin) / (T.boucle - T.fin)));
      }
      if (a <= 0.02) continue;
      if (this.fen[i] && allume > 0) c = Math.random() < 0.002 ? FENETRE : (this.x[i] * 7 + this.y[i]) % 10 < allume * 10 ? 11 : FENETRE;
      if (c !== derniere) {
        ctx.fillStyle = PALETTE[c];
        derniere = c;
      }
      ctx.globalAlpha = a;
      ctx.fillRect(Math.round(this.x[i]) * s, Math.round(this.y[i]) * s, s, s);
    }
    ctx.globalAlpha = 1;

    // ---- Loupe qui balaie le logo
    if (phase === 6 && t > T.loupe && t < T.finLoupe) {
      const k = ease((t - T.loupe) / (T.finLoupe - T.loupe));
      const lx = (14 + k * (COLS - 28)) * s;
      const ly = (ROWS / 2 - 4 + Math.sin(k * Math.PI * 2) * 3) * s;
      const r = 13 * s;
      const zoom = 1.7;
      ctx.save();
      ctx.beginPath();
      ctx.arc(lx, ly, r, 0, Math.PI * 2);
      ctx.clip();
      const dpr = this.cv().nativeElement.width / W;
      ctx.drawImage(
        this.cv().nativeElement,
        (lx - r / zoom) * dpr, (ly - r / zoom) * dpr, ((2 * r) / zoom) * dpr, ((2 * r) / zoom) * dpr,
        lx - r, ly - r, 2 * r, 2 * r,
      );
      ctx.fillStyle = 'rgba(255,255,255,0.08)';
      ctx.fillRect(lx - r, ly - r, 2 * r, 2 * r);
      ctx.restore();
      ctx.strokeStyle = 'rgba(255,255,255,0.9)';
      ctx.lineWidth = Math.max(2, s * 0.8);
      ctx.beginPath();
      ctx.arc(lx, ly, r, 0, Math.PI * 2);
      ctx.stroke();
      ctx.strokeStyle = '#34d3b1';
      ctx.lineWidth = Math.max(3, s * 1.4);
      ctx.beginPath();
      ctx.moveTo(lx + r * 0.72, ly + r * 0.72);
      ctx.lineTo(lx + r * 1.25, ly + r * 1.25);
      ctx.stroke();
    }

    // ---- Bord inferieur qui se dissout en pixels
    ctx.globalCompositeOperation = 'destination-out';
    for (let i = 0; i < COLS; i++) {
      const h = this.bordure[i];
      ctx.fillRect(i * s, (ROWS - h) * s, s, h * s);
      if ((i * 7) % 5 === 0) ctx.fillRect(i * s, (ROWS - h - 2) * s, s, s);
    }
    ctx.globalCompositeOperation = 'source-over';
  }
}
