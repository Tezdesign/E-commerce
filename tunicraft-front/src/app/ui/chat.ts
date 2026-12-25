import { Component, ElementRef, effect, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Action, SUGGESTIONS } from '../core/assistant-kb';
import { AssistantService } from '../core/assistant';
import { Icon } from './icon';

/** Mini markdown sur, pour les reponses : texte echappe, puis gras, italique, code, listes, sauts de ligne */
function rendre(texte: string): string {
  const echappe = texte.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  const enLigne = (l: string) =>
    l
      .replace(/`([^`]+)`/g, '<code>$1</code>')
      .replace(/\*\*([^*]+)\*\*/g, '<b>$1</b>')
      .replace(/(^|[\s(])_([^_]+)_(?=[\s).,;:!?]|$)/g, '$1<i>$2</i>');
  const lignes = echappe.split('\n');
  let html = '';
  let liste: 'ul' | 'ol' | null = null;
  const fermer = () => {
    if (liste) html += `</${liste}>`;
    liste = null;
  };
  for (const brute of lignes) {
    const puce = brute.match(/^\s*[-•]\s+(.*)/);
    const num = brute.match(/^\s*\d+[.)]\s+(.*)/);
    if (puce || num) {
      const type = puce ? 'ul' : 'ol';
      if (liste !== type) {
        fermer();
        html += `<${type}>`;
        liste = type;
      }
      html += `<li>${enLigne((puce ?? num)![1])}</li>`;
    } else {
      fermer();
      if (brute.trim()) html += `<p>${enLigne(brute)}</p>`;
    }
  }
  fermer();
  return html;
}

@Component({
  selector: 'app-chat',
  imports: [FormsModule, Icon],
  template: `
    <button class="chat-fab" [class.open]="ouvert()" (click)="basculer()" aria-label="Assistant">
      <span class="fab-icon fab-chat">
        <svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 12a8 8 0 0 1-11.6 7.1L4 20.5l1.4-5A8 8 0 1 1 21 12z"/><path d="M8.5 11h.01M12 11h.01M15.5 11h.01"/>
        </svg>
      </span>
      <span class="fab-icon fab-close"><app-icon name="x" [size]="24" [stroke]="2.4" /></span>
      @if (!ouvert() && !vu()) { <span class="fab-ping"></span> }
    </button>

    @if (ouvert()) {
      <section class="chat" role="dialog" aria-label="Assistant TuniCraft">
        <header class="chat-head">
          <span class="bot-avatar">
            <svg viewBox="0 0 32 32" width="18" height="18" aria-hidden="true">
              <path d="M16 2 30 16 16 30 2 16Z" fill="none" stroke="currentColor" stroke-width="2.6"/>
              <path d="M16 9 23 16 16 23 9 16Z" fill="currentColor"/>
            </svg>
          </span>
          <div class="grow">
            <div class="chat-title">Assistant TuniCraft</div>
            <div class="chat-sub">
              <span class="dot-on"></span>
              {{ assistant.mode() === 'claude' ? 'Propulsé par Claude' : assistant.mode() === 'local' ? 'Mode local' : 'En ligne' }} · tes données en direct
            </div>
          </div>
          <button class="chat-tool" (click)="assistant.vider()" title="Nouvelle conversation"><app-icon name="refresh" [size]="16" /></button>
          <button class="chat-tool" (click)="ouvert.set(false)" title="Fermer"><app-icon name="x" [size]="16" /></button>
        </header>

        <div class="chat-body" #corps>
          @for (m of assistant.messages(); track m.id) {
            <div class="msg" [class]="'msg msg-' + m.role">
              @if (m.role === 'bot') {
                <span class="msg-avatar">TC</span>
              }
              <div class="bubble-wrap">
                <div class="bubble" [innerHTML]="html(m.texte)"></div>
                @if (m.actions?.length) {
                  <div class="msg-actions">
                    @for (a of m.actions; track a.libelle) {
                      <button (click)="ouvrir(a)">{{ a.libelle }} <app-icon [name]="a.externe ? 'route' : 'chevron'" [size]="12" /></button>
                    }
                  </div>
                }
                @if (m.source === 'claude') { <div class="msg-src">Réponse de Claude</div> }
              </div>
            </div>
          }
          @if (assistant.reflechit()) {
            <div class="msg msg-bot">
              <span class="msg-avatar">TC</span>
              <div class="bubble typing"><span></span><span></span><span></span></div>
            </div>
          }
        </div>

        @if (assistant.messages().length <= 1) {
          <div class="chat-suggest">
            @for (s of suggestions; track s) {
              <button (click)="envoyer(s)">{{ s }}</button>
            }
          </div>
        }

        <form class="chat-input" (ngSubmit)="envoyer(saisie)">
          <input name="q" [(ngModel)]="saisie" placeholder="Pose ta question sur tes paiements…" autocomplete="off" #champ
            (keydown.enter)="$event.preventDefault(); envoyer(saisie)" />
          <button type="submit" [disabled]="!saisie.trim() || assistant.reflechit()" aria-label="Envoyer">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M22 2 11 13"/><path d="M22 2 15 22l-4-9-9-4z"/>
            </svg>
          </button>
        </form>
      </section>
    }
  `,
})
export class Chat {
  protected assistant = inject(AssistantService);
  private router = inject(Router);
  private corps = viewChild<ElementRef<HTMLElement>>('corps');
  private champ = viewChild<ElementRef<HTMLInputElement>>('champ');

  ouvert = signal(false);
  vu = signal(false);
  saisie = '';
  suggestions = SUGGESTIONS;
  private cache = new Map<string, string>();

  constructor() {
    // Defile vers le bas a chaque nouveau message
    effect(() => {
      this.assistant.messages();
      this.assistant.reflechit();
      const el = this.corps()?.nativeElement;
      if (el) setTimeout(() => el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' }), 30);
    });
  }

  basculer(): void {
    this.ouvert.set(!this.ouvert());
    if (this.ouvert()) {
      this.vu.set(true);
      this.assistant.accueillir();
      setTimeout(() => this.champ()?.nativeElement.focus(), 250);
    }
  }

  envoyer(texte: string): void {
    if (!texte.trim()) return;
    this.saisie = '';
    this.assistant.envoyer(texte);
  }

  ouvrir(a: Action): void {
    if (a.externe) {
      window.open(a.lien, '_blank', 'noopener');
    } else {
      this.router.navigateByUrl(a.lien);
    }
  }

  html(texte: string): string {
    let h = this.cache.get(texte);
    if (!h) {
      h = rendre(texte);
      this.cache.set(texte, h);
    }
    return h;
  }
}
