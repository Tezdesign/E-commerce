import {
  HttpClient,
  HttpErrorResponse,
  HttpHeaders,
  HttpParams,
  HttpResponse,
} from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import {
  Facture,
  Page,
  PaiementRequest,
  ProblemDetail,
  Remboursement,
  Sante,
  StatutTransaction,
  Transaction,
} from './models';

/**
 * Tous les appels HTTP vers le microservice Paiement.
 * Les URL sont relatives : le proxy d'Angular les relaie vers la Gateway (voir core/config.ts).
 */
@Injectable({ providedIn: 'root' })
export class PaiementApi {
  private http = inject(HttpClient);
  private base = '';

  /** POST /paiements avec Idempotency-Key : le meme clic renvoye deux fois ne debite qu'une fois */
  /** Reponse complete : 201 (cree) ou 200 (cle deja utilisee), en-tete Location */
  payer(requete: PaiementRequest, cleIdempotence: string): Observable<HttpResponse<Transaction>> {
    const headers = new HttpHeaders({ 'Idempotency-Key': cleIdempotence });
    return this.http.post<Transaction>(`${this.base}/paiements`, requete, {
      headers,
      observe: 'response',
    });
  }

  lister(filtres: {
    commandeId?: string;
    clientId?: string;
    statut?: StatutTransaction | '';
    page?: number;
    size?: number;
  }): Observable<Page<Transaction>> {
    let params = new HttpParams()
      .set('page', filtres.page ?? 0)
      .set('size', filtres.size ?? 10);
    if (filtres.commandeId) params = params.set('commandeId', filtres.commandeId.trim());
    if (filtres.clientId) params = params.set('clientId', filtres.clientId.trim());
    if (filtres.statut) params = params.set('statut', filtres.statut);
    return this.http.get<Page<Transaction>>(`${this.base}/paiements`, { params });
  }

  /**
   * Toutes les transactions visibles (tableau de bord, resumes).
   * Paiement limite size a 100 (400 au-dela) : on lit la page 0, puis les pages suivantes en parallele.
   */
  listerTout(): Observable<Transaction[]> {
    return this.lister({ page: 0, size: 100 }).pipe(
      switchMap((p0) => {
        if (p0.totalPages <= 1) return of(p0.content);
        const autres = Array.from({ length: p0.totalPages - 1 }, (_, i) => this.lister({ page: i + 1, size: 100 }));
        return forkJoin(autres).pipe(map((pages) => [...p0.content, ...pages.flatMap((p) => p.content)]));
      }),
    );
  }

  detail(id: number): Observable<Transaction> {
    return this.http.get<Transaction>(`${this.base}/paiements/${id}`);
  }

  remboursements(id: number): Observable<Remboursement[]> {
    return this.http.get<Remboursement[]>(`${this.base}/paiements/${id}/remboursements`);
  }

  /** ADMIN uniquement (@PreAuthorize cote Paiement) */
  rembourser(id: number, montant: number, motif: string): Observable<Remboursement> {
    return this.http.post<Remboursement>(`${this.base}/paiements/${id}/remboursements`, {
      montant,
      motif,
    });
  }

  factures(clientId?: string): Observable<Facture[]> {
    const params = clientId ? new HttpParams().set('clientId', clientId) : undefined;
    return this.http.get<Facture[]>(`${this.base}/factures`, { params });
  }

  facturePdf(id: number): Observable<Blob> {
    return this.http.get(`${this.base}/factures/${id}/pdf`, { responseType: 'blob' });
  }

  etatPasserelle(): Observable<{ passerelleDisponible: boolean }> {
    return this.http.get<{ passerelleDisponible: boolean }>(`${this.base}/simulation/passerelle`);
  }

  panne(): Observable<{ passerelleDisponible: boolean }> {
    return this.http.post<{ passerelleDisponible: boolean }>(
      `${this.base}/simulation/passerelle/panne`,
      {},
    );
  }

  retablir(): Observable<{ passerelleDisponible: boolean }> {
    return this.http.post<{ passerelleDisponible: boolean }>(
      `${this.base}/simulation/passerelle/retablir`,
      {},
    );
  }

  santeGateway(): Observable<Sante> {
    return this.http.get<Sante>('/gateway-health');
  }

  santePaiement(): Observable<Sante> {
    return this.http.get<Sante>('/paiement-health');
  }
}

/** Transforme une erreur HTTP en phrase lisible (Problem Details, fallback Gateway, reseau) */
export function messageErreur(err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) return 'Erreur inattendue.';
  if (err.status === 0 || (err.status >= 502 && err.status <= 504 && !err.error?.title && !err.error?.detail && !err.error?.message)) {
    return 'Le serveur ne répond pas. Vérifie que les conteneurs tournent (docker compose ps).';
  }
  const p = (err.error ?? {}) as ProblemDetail;
  if (p.errors && Object.keys(p.errors).length) {
    return Object.values(p.errors).join(' · ');
  }
  const titre = p.title ?? err.statusText;
  const detail = p.detail ?? p.message ?? '';
  return `${err.status} ${titre}${detail ? ' : ' + detail : ''}`;
}
