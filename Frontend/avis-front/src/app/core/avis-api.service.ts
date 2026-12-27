import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from '../config';
import {
  Avis, AvisSaisi, EtatSimulation, MotifSignalement, NoteArtisan, NoteDetail, NoteProduit, Page, Signalement,
  StatutAvis, TriAvis,
} from './models';

export interface FiltreAvis {
  produitId?: number;
  artisanId?: string;
  note?: number;
  tri?: TriAvis;
  page: number;
  size: number;
}

/** Appels REST vers le microservice Avis (mêmes routes que dans Swagger). */
@Injectable({ providedIn: 'root' })
export class AvisApi {
  private readonly http = inject(HttpClient);
  private readonly api = `${CONFIG.apiUrl}/api`;
  private readonly simulation = CONFIG.simulationUrl;

  // ---------- Lecture publique ----------
  lister(filtre: FiltreAvis): Observable<Page<Avis>> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(filtre)) {
      if (valeur !== undefined) params = params.set(cle, valeur);
    }
    return this.http.get<Page<Avis>>(`${this.api}/avis`, { params });
  }

  produits(page: number, size: number, artisanId?: string): Observable<Page<NoteProduit>> {
    const params = { page, size, ...(artisanId ? { artisanId } : {}) };
    return this.http.get<Page<NoteProduit>>(`${this.api}/produits/notes`, { params });
  }

  noteProduit(produitId: number): Observable<NoteDetail> {
    return this.http.get<NoteDetail>(`${this.api}/produits/${produitId}/note`);
  }

  noteArtisan(artisanId: string): Observable<NoteArtisan> {
    return this.http.get<NoteArtisan>(`${this.api}/artisans/${encodeURIComponent(artisanId)}/note`);
  }

  // ---------- Client ----------
  mesAvis(page: number, size: number): Observable<Page<Avis>> {
    return this.http.get<Page<Avis>>(`${this.api}/avis/me`, { params: { page, size } });
  }

  publier(produitId: number, avis: AvisSaisi): Observable<Avis> {
    return this.http.post<Avis>(`${this.api}/avis`, { produitId, ...avis });
  }

  modifier(id: number, avis: AvisSaisi): Observable<Avis> {
    return this.http.put<Avis>(`${this.api}/avis/${id}`, avis);
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.api}/avis/${id}`);
  }

  signaler(id: number, motif: MotifSignalement, precisions: string): Observable<Signalement> {
    return this.http.post<Signalement>(`${this.api}/avis/${id}/signalements`, { motif, precisions });
  }

  // ---------- Modération ----------
  moderation(statut: StatutAvis, page: number, size: number): Observable<Page<Avis>> {
    return this.http.get<Page<Avis>>(`${this.api}/avis/moderation`, { params: { statut, page, size } });
  }

  signalements(id: number): Observable<Signalement[]> {
    return this.http.get<Signalement[]>(`${this.api}/avis/${id}/signalements`);
  }

  changerStatut(id: number, statut: StatutAvis): Observable<Avis> {
    return this.http.patch<Avis>(`${this.api}/avis/${id}/statut`, { statut });
  }

  // ---------- Simulation ----------
  etatSimulation(): Observable<EtatSimulation> {
    return this.http.get<EtatSimulation>(this.simulation);
  }

  simulerAchat(clientId: string, produitId: number): Observable<unknown> {
    return this.http.post(`${this.simulation}/achats`, { clientId, produitId });
  }

  simulerPanne(active: boolean): Observable<unknown> {
    return this.http.put(`${this.simulation}/panne`, { active });
  }

  simulerProduit(produitId: number, nom: string, artisanId: string, retire: boolean): Observable<unknown> {
    return this.http.post(`${this.simulation}/produits`, { produitId, nom, artisanId, retire });
  }
}

/** Message lisible à partir d'une réponse d'erreur (format Problem Details du backend). */
export function messageErreur(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return `Service injoignable : est-il démarré sur ${CONFIG.apiUrl} ?`;
    if (err.status === 401) return 'Session expirée : reconnectez-vous.';
    const detail = (err.error as { detail?: string } | null)?.detail;
    if (detail) return detail;
    return err.status === 403 ? 'Accès refusé : rôle insuffisant.' : `Erreur ${err.status}`;
  }
  return err instanceof Error ? err.message : 'Erreur inattendue';
}
