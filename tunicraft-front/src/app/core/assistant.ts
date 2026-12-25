import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { catchError, firstValueFrom, of } from 'rxjs';
import { PaiementApi } from './api';
import { Action, CONNAISSANCES } from './assistant-kb';
import { AuthService } from './auth';
import { Facture, LIBELLES_METHODE, LIBELLES_STATUT, Sante, Transaction } from './models';

export interface Message {
  id: number;
  role: 'user' | 'bot';
  texte: string;
  actions?: Action[];
  source?: 'claude' | 'local';
}

type Mode = 'inconnu' | 'claude' | 'local';

const sansAccents = (s: string) =>
  s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[’']/g, ' ');
const tnd = (n: number) => `${Number(n).toFixed(3)} TND`;
const encaissee = (t: Transaction) => t.statut !== 'REFUSEE' && t.statut !== 'EN_ATTENTE';

/** Modele Claude utilise en mode Claude (via le proxy de developpement /claude) */
const MODELE = 'claude-sonnet-5-5';

/**
 * Assistant de l'interface.
 * - Mode Claude : si le serveur de developpement Angular a une cle ANTHROPIC_API_KEY (proxy.conf.js),
 *   les questions partent vers l'API Claude avec le contexte du projet et des donnees de l'utilisateur.
 *   La cle reste dans le proxy : elle n'est jamais envoyee au navigateur.
 * - Mode local (par defaut) : base de connaissances du microservice + calculs sur les vraies donnees.
 */
@Injectable({ providedIn: 'root' })
export class AssistantService {
  private api = inject(PaiementApi);
  private http = inject(HttpClient);
  private auth = inject(AuthService);

  readonly messages = signal<Message[]>([]);
  readonly reflechit = signal(false);
  readonly mode = signal<Mode>('inconnu');
  private compteur = 0;

  accueillir(): void {
    if (this.messages().length) return;
    this.ajouter({
      role: 'bot',
      source: 'local',
      texte: `Bonjour **${this.auth.nomComplet.split(' ')[0]}** ! Je suis l'assistant du microservice **Paiement** de TuniCraft.

Je peux :
- résumer **tes paiements** et tes factures ;
- retrouver une **commande** (ex. \`CMD-1001\`) ou une **facture** ;
- donner l'**état des services** ;
- expliquer l'architecture, les codes d'erreur, RabbitMQ, Keycloak…`,
    });
  }

  vider(): void {
    this.messages.set([]);
    this.accueillir();
  }

  async envoyer(texte: string): Promise<void> {
    const q = texte.trim();
    if (!q || this.reflechit()) return;
    this.ajouter({ role: 'user', texte: q });
    this.reflechit.set(true);
    const debut = Date.now();
    let reponse: Omit<Message, 'id'>;

    if (this.mode() !== 'local') {
      const claude = await this.demanderClaude();
      if (claude) {
        this.mode.set('claude');
        reponse = { role: 'bot', texte: claude, source: 'claude', actions: this.actionsPour(q) };
      } else {
        const premiere = this.mode() === 'inconnu';
        this.mode.set('local');
        reponse = await this.repondreLocalement(q);
        if (premiere) {
          reponse.texte += `\n\n_Mode local : aucune clé API Claude n'est configurée dans le proxy._`;
        }
      }
    } else {
      reponse = await this.repondreLocalement(q);
    }

    // Petit delai minimal pour que l'indicateur de saisie soit visible
    await new Promise((r) => setTimeout(r, Math.max(0, 450 - (Date.now() - debut))));
    this.ajouter(reponse);
    this.reflechit.set(false);
  }

  // ---------------------------------------------------------------- Mode Claude

  private async demanderClaude(): Promise<string | null> {
    try {
      const contexte = await this.contexte();
      // Sans le message d'accueil (l'API Claude attend un premier message de l'utilisateur)
      const historique = this.messages()
        .slice(1)
        .slice(-10)
        .map((m) => ({ role: m.role === 'user' ? 'user' : 'assistant', content: m.texte }));
      while (historique.length && historique[0].role !== 'user') historique.shift();
      const rep = await firstValueFrom(
        this.http.post<{ content: { type: string; text?: string }[] }>('/claude/v1/messages', {
          model: MODELE,
          max_tokens: 900,
          system: this.promptSysteme(contexte),
          messages: historique,
        }),
      );
      const texte = rep.content.filter((c) => c.type === 'text').map((c) => c.text).join('\n').trim();
      return texte || null;
    } catch (e) {
      if (e instanceof HttpErrorResponse && e.status === 429) {
        return "Le service Claude est momentanément saturé (429). Réessaie dans quelques secondes.";
      }
      return null;
    }
  }

  private promptSysteme(contexte: string): string {
    const kb = CONNAISSANCES.map((c) => c.reponse).join('\n\n');
    return `Tu es l'assistant intégré de l'interface Angular du microservice Paiement de TuniCraft
(projet étudiant ESPRIT, module Applications Web Distribuées). Réponds en français, de façon claire et concise,
en markdown simple (gras, listes, \`code\`). Appuie-toi d'abord sur les connaissances et les données ci-dessous ;
si une information n'y figure pas, dis-le au lieu d'inventer.

Utilisateur connecté : ${this.auth.nomComplet} (${this.auth.username}), rôle ${this.auth.role}${this.auth.estAdmin ? '' : `, client ${this.auth.clientId}`}.

CONNAISSANCES DU PROJET
${kb}

DONNÉES ACTUELLES (lues à l'instant via l'API Gateway)
${contexte}`;
  }

  private async contexte(): Promise<string> {
    const [tx, factures, sante] = await Promise.all([
      firstValueFrom(this.api.listerTout().pipe(catchError(() => of<Transaction[]>([])))),
      firstValueFrom(this.api.factures().pipe(catchError(() => of<Facture[]>([])))),
      firstValueFrom(
        this.api.santePaiement().pipe(catchError((e) => of<Sante>(e?.error?.status ? e.error : { status: 'DOWN' }))),
      ),
    ]);
    const enc = tx.filter(encaissee);
    const lignes = [...tx]
      .sort((a, b) => b.id - a.id)
      .slice(0, 25)
      .map((t) => `#${t.id} ${t.commandeId} ${t.clientId} ${t.montant} TND ${t.methode} ${t.statut} ${t.dateCreation}`);
    return [
      `Transactions : ${tx.length}, encaissé : ${tnd(enc.reduce((s, t) => s + Number(t.montant), 0))}`,
      `Factures : ${factures.length}`,
      `Santé Paiement : ${sante.status} ; ${Object.entries(sante.components ?? {}).map(([k, v]) => `${k}=${v.status}`).join(', ')}`,
      `25 dernières transactions :`,
      ...lignes,
    ].join('\n');
  }

  // ---------------------------------------------------------------- Mode local

  private async repondreLocalement(question: string): Promise<Omit<Message, 'id'>> {
    const q = sansAccents(question);
    const rep = (texte: string, actions?: Action[]) => ({ role: 'bot' as const, texte, actions, source: 'local' as const });

    // 1. Une commande ou une facture precise
    const cmd = question.match(/CMD-[A-Z0-9-]+/i)?.[0].toUpperCase();
    const fac = question.match(/FAC-\d{4}-\d+/i)?.[0].toUpperCase();
    const montant = question.match(/(\d+(?:[.,]\d{1,3})?)\s*(?:tnd|dt|dinars?)/i)?.[1]?.replace(',', '.');
    if (cmd && /\b(payer|paye|regler|regle)\b/.test(q)) {
      const lien = `/payer?commandeId=${encodeURIComponent(cmd)}${montant ? `&montant=${montant}` : ''}`;
      return rep(`Je prépare le paiement de **${cmd}**${montant ? ` pour **${montant} TND**` : ''}. Vérifie les informations, puis clique sur **Payer**.`, [
        { libelle: `Payer ${cmd}`, lien },
      ]);
    }
    if (cmd) return this.chercherCommande(cmd);
    if (fac) return this.chercherFacture(fac);

    // 2. Questions sur les donnees
    if (/\b(bonjour|salut|hello|aide|help|que sais tu|tu peux)\b/.test(q)) {
      return rep(`Voici ce que je sais faire :
- « **Résume mes paiements** », « **Combien aujourd'hui ?** »
- « **Dernier paiement** », « **Paiements refusés** », « **En attente** »
- « **Où en est CMD-1001 ?** », « **Facture FAC-2026-000011** »
- « **Payer CMD-TEST-77 119 TND** »
- « **État des services** »
- Questions de cours : Eureka, Gateway, Keycloak, RabbitMQ, OpenFeign, idempotence, codes 401 à 503…`);
    }
    if (/(etat des services|etat du systeme|sante des|services? (sont|est)|est (up|down)|en ligne|en panne \?)/.test(q)) {
      return this.etatServices();
    }
    if (/(dernier|derniere|recent)/.test(q)) return this.dernier();
    if (/refus/.test(q) && /(paiement|transaction|liste|quels|combien|mes)/.test(q)) return this.liste('REFUSEE');
    if (/(en attente|attente)/.test(q) && /(paiement|transaction|liste|quels|combien|mes)/.test(q)) return this.liste('EN_ATTENTE');
    if (/aujourd/.test(q)) return this.resume(true);
    if (/(resume|bilan|statistique|stats|combien|total|chiffre|encaisse|mes paiements|mes factures|meilleur client|top)/.test(q)) {
      return this.resume(false);
    }

    // 3. Base de connaissances (meilleur score de mots-cles)
    let meilleure: { score: number; i: number } = { score: 0, i: -1 };
    CONNAISSANCES.forEach((c, i) => {
      const score = c.cles.reduce((s, k) => s + (q.includes(k) ? k.length : 0), 0);
      if (score > meilleure.score) meilleure = { score, i };
    });
    if (meilleure.i >= 0) {
      const c = CONNAISSANCES[meilleure.i];
      return rep(c.reponse, c.actions);
    }

    return rep(`Je n'ai pas compris cette question en mode local. Essaie par exemple :
- « Résume mes paiements »
- « Où en est CMD-1001 ? »
- « Explique le circuit breaker »
- « Que veut dire 503 ? »`);
  }

  private async resume(jour: boolean): Promise<Omit<Message, 'id'>> {
    const tous = await firstValueFrom(this.api.listerTout().pipe(catchError(() => of<Transaction[]>([]))));
    const j = new Date().toDateString();
    const tx = jour ? tous.filter((t) => new Date(t.dateCreation).toDateString() === j) : tous;
    const enc = tx.filter(encaissee);
    const total = enc.reduce((s, t) => s + Number(t.montant), 0);
    const parStatut = Object.entries(LIBELLES_STATUT)
      .map(([s, l]) => [l, tx.filter((t) => t.statut === s).length] as const)
      .filter(([, n]) => n > 0)
      .map(([l, n]) => `${l} : **${n}**`)
      .join(' · ');
    const qui = this.auth.estAdmin ? 'Sur toute la plateforme' : `Pour ${this.auth.clientId}`;
    let texte = `${qui}${jour ? ", **aujourd'hui**" : ''} :
- **${tx.length}** transaction(s), **${enc.length}** encaissée(s)
- Montant encaissé : **${tnd(total)}**
- Panier moyen : **${tnd(enc.length ? total / enc.length : 0)}**${parStatut ? `\n- ${parStatut}` : ''}`;
    if (this.auth.estAdmin && enc.length) {
      const parClient = new Map<string, number>();
      enc.forEach((t) => parClient.set(t.clientId, (parClient.get(t.clientId) ?? 0) + Number(t.montant)));
      const [top, v] = [...parClient.entries()].sort((a, b) => b[1] - a[1])[0];
      texte += `\n- Meilleur client : **${top}** (${tnd(v)})`;
    }
    if (!tx.length) texte = `${qui}${jour ? ", aujourd'hui" : ''}, il n'y a **aucune transaction** pour le moment.`;
    return { role: 'bot', source: 'local', texte, actions: [{ libelle: 'Tableau de bord', lien: '/' }, { libelle: 'Transactions', lien: '/transactions' }] };
  }

  private async dernier(): Promise<Omit<Message, 'id'>> {
    const tx = await firstValueFrom(this.api.listerTout().pipe(catchError(() => of<Transaction[]>([]))));
    const t = [...tx].sort((a, b) => b.id - a.id)[0];
    if (!t) return { role: 'bot', source: 'local', texte: 'Aucun paiement pour le moment.' };
    return {
      role: 'bot',
      source: 'local',
      texte: `Dernier paiement : **#${t.id}**, commande **${t.commandeId}** (${t.clientId})
- **${tnd(t.montant)}** par ${LIBELLES_METHODE[t.methode]}
- Statut : **${LIBELLES_STATUT[t.statut]}**
- Le ${new Date(t.dateCreation).toLocaleString('fr-FR')}`,
      actions: [{ libelle: `Ouvrir #${t.id}`, lien: `/transactions/${t.id}` }],
    };
  }

  private async liste(statut: 'REFUSEE' | 'EN_ATTENTE'): Promise<Omit<Message, 'id'>> {
    const tx = (await firstValueFrom(this.api.listerTout().pipe(catchError(() => of<Transaction[]>([])))))
      .filter((t) => t.statut === statut)
      .sort((a, b) => b.id - a.id);
    const titre = statut === 'REFUSEE' ? 'refusé(s)' : 'en attente';
    if (!tx.length) return { role: 'bot', source: 'local', texte: `Aucun paiement ${titre}.` };
    const lignes = tx.slice(0, 6).map((t) => `- **#${t.id}** ${t.commandeId} · ${tnd(t.montant)} · ${t.clientId}`).join('\n');
    const pourquoi = statut === 'REFUSEE'
      ? '\n\nUn refus vient de la passerelle simulée : montant supérieur à **5000 TND**.'
      : '\n\nUn virement reste en attente jusqu\'à la confirmation par le **webhook**.';
    return { role: 'bot', source: 'local', texte: `**${tx.length}** paiement(s) ${titre} :\n${lignes}${tx.length > 6 ? '\n- …' : ''}${pourquoi}`, actions: [{ libelle: 'Voir la liste', lien: '/transactions' }] };
  }

  private async chercherCommande(cmd: string): Promise<Omit<Message, 'id'>> {
    const tx = await firstValueFrom(this.api.lister({ commandeId: cmd, size: 20 }).pipe(catchError(() => of(null))));
    const l = tx?.content ?? [];
    if (!l.length) {
      return {
        role: 'bot',
        source: 'local',
        texte: `Aucun paiement trouvé pour **${cmd}**${this.auth.estAdmin ? '' : ' sur ton compte'}. Elle n'a peut-être pas encore été payée.`,
        actions: [{ libelle: `Payer ${cmd}`, lien: `/payer?commandeId=${encodeURIComponent(cmd)}` }],
      };
    }
    const lignes = l
      .map((t) => `- **#${t.id}** · ${tnd(t.montant)} · ${LIBELLES_STATUT[t.statut]} · ${new Date(t.dateCreation).toLocaleString('fr-FR')}`)
      .join('\n');
    return {
      role: 'bot',
      source: 'local',
      texte: `Commande **${cmd}** (${l[0].clientId}) :\n${lignes}`,
      actions: l.slice(0, 3).map((t) => ({ libelle: `Ouvrir #${t.id}`, lien: `/transactions/${t.id}` })),
    };
  }

  private async chercherFacture(numero: string): Promise<Omit<Message, 'id'>> {
    const f = (await firstValueFrom(this.api.factures().pipe(catchError(() => of<Facture[]>([]))))).find((x) => x.numero === numero);
    if (!f) return { role: 'bot', source: 'local', texte: `Facture **${numero}** introuvable${this.auth.estAdmin ? '' : ' sur ton compte'}.` };
    return {
      role: 'bot',
      source: 'local',
      texte: `Facture **${f.numero}** — commande ${f.commandeId}, client ${f.clientId}
- HT **${tnd(f.montantHT)}** · TVA **${tnd(f.tva)}** · TTC **${tnd(f.montantTTC)}**
- Émise le ${new Date(f.dateEmission).toLocaleDateString('fr-FR')}`,
      actions: [{ libelle: 'Ouvrir la transaction', lien: `/transactions/${f.transactionId}` }, { libelle: 'Factures', lien: '/facturation' }],
    };
  }

  private async etatServices(): Promise<Omit<Message, 'id'>> {
    const [gw, p] = await Promise.all([
      firstValueFrom(this.api.santeGateway().pipe(catchError(() => of<Sante>({ status: 'DOWN' })))),
      firstValueFrom(this.api.santePaiement().pipe(catchError((e) => of<Sante>(e?.error?.status ? e.error : { status: 'DOWN' })))),
    ]);
    const icone = (s?: string) => (s === 'UP' ? '🟢' : s === 'DOWN' ? '🔴' : '⚪');
    const c = p.components ?? {};
    const raison = c['passerelle']?.status === 'DOWN' ? `\n\nLa passerelle est en panne : « ${c['passerelle']?.details?.['raison'] ?? 'indisponible'} ».` : '';
    return {
      role: 'bot',
      source: 'local',
      texte: `**État des services** :
- ${icone(gw.status)} API Gateway : **${gw.status}**
- ${icone(p.status)} Paiement : **${p.status}**
- ${icone(c['passerelle']?.status)} Passerelle de paiement : **${c['passerelle']?.status ?? '?'}**
- ${icone(c['db']?.status)} MySQL : **${c['db']?.status ?? '?'}**
- ${icone(c['discoveryComposite']?.status)} Eureka (vu par Paiement) : **${c['discoveryComposite']?.status ?? '?'}**${raison}`,
      actions: this.auth.estAdmin ? [{ libelle: 'Simulation de panne', lien: '/admin/panne' }] : undefined,
    };
  }

  /** En mode Claude, propose quand meme des liens utiles selon la question */
  private actionsPour(question: string): Action[] | undefined {
    const cmd = question.match(/CMD-[A-Z0-9-]+/i)?.[0].toUpperCase();
    if (cmd) return [{ libelle: `Chercher ${cmd}`, lien: `/transactions` }];
    const q = sansAccents(question);
    const c = CONNAISSANCES.find((k) => k.actions && k.cles.some((m) => q.includes(m)));
    return c?.actions;
  }

  private ajouter(m: Omit<Message, 'id'>): void {
    this.messages.update((l) => [...l, { ...m, id: ++this.compteur }]);
  }
}
