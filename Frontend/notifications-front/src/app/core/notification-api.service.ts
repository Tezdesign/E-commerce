import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CONFIG } from '../config';
import {
  Modele, ModeleRequest, Notification, Page, Preferences, SimulationRequest, SimulationResponse, StatutNotification,
} from './models';

/** Appels REST vers le microservice Notifications (mêmes routes que dans Swagger). */
@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly http = inject(HttpClient);
  private readonly api = CONFIG.apiUrl;

  // ---------- Utilisateur connecté ----------
  mesNotifications(page: number, size: number, lue?: boolean): Observable<Page<Notification>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (lue !== undefined) params = params.set('lue', lue);
    return this.http.get<Page<Notification>>(`${this.api}/api/notifications/me`, { params });
  }

  compterNonLues(): Observable<{ nonLues: number }> {
    return this.http.get<{ nonLues: number }>(`${this.api}/api/notifications/me/non-lues/count`);
  }

  lire(id: number): Observable<Notification> {
    return this.http.patch<Notification>(`${this.api}/api/notifications/${id}/lire`, null);
  }

  lireTout(): Observable<{ misesAJour: number }> {
    return this.http.patch<{ misesAJour: number }>(`${this.api}/api/notifications/me/lire-tout`, null);
  }

  preferences(): Observable<Preferences> {
    return this.http.get<Preferences>(`${this.api}/api/notifications/me/preferences`);
  }

  changerPreferences(p: Preferences): Observable<Preferences> {
    return this.http.put<Preferences>(`${this.api}/api/notifications/me/preferences`, p);
  }

  // ---------- Administration ----------
  rechercher(page: number, size: number, statut?: StatutNotification, destinataireId?: string): Observable<Page<Notification>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (statut) params = params.set('statut', statut);
    if (destinataireId) params = params.set('destinataireId', destinataireId);
    return this.http.get<Page<Notification>>(`${this.api}/api/notifications`, { params });
  }

  relancer(id: number): Observable<Notification> {
    return this.http.post<Notification>(`${this.api}/api/notifications/${id}/relancer`, null);
  }

  modeles(): Observable<Modele[]> {
    return this.http.get<Modele[]>(`${this.api}/api/modeles`);
  }

  creerModele(m: ModeleRequest): Observable<Modele> {
    return this.http.post<Modele>(`${this.api}/api/modeles`, m);
  }

  modifierModele(id: number, m: ModeleRequest): Observable<Modele> {
    return this.http.put<Modele>(`${this.api}/api/modeles/${id}`, m);
  }

  changerActivation(id: number, actif: boolean): Observable<Modele> {
    return this.http.patch<Modele>(`${this.api}/api/modeles/${id}/activation`, null, { params: { actif } });
  }

  simuler(e: SimulationRequest): Observable<SimulationResponse> {
    return this.http.post<SimulationResponse>(`${this.api}/api/simulation/evenements`, e);
  }
}

/** Message lisible à partir d'une réponse d'erreur (format Problem Details du backend). */
export function messageErreur(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return 'Microservice injoignable : est-il démarré sur ' + CONFIG.apiUrl + ' ?';
    if (err.status === 401) return 'Session expirée : reconnectez-vous.';
    if (err.status === 403) return 'Accès refusé : rôle insuffisant.';
    const detail = (err.error as { detail?: string } | null)?.detail;
    return detail ? `${detail} (${err.status})` : `Erreur ${err.status}`;
  }
  return 'Erreur inattendue';
}
