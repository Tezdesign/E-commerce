import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Avis, AvisSaisi, MotifSignalement, NoteArtisan, NoteDetail, NoteProduit, Page, Signalement,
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
  private readonly api = '/api';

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
}
