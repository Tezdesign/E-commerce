package tn.esprit.artisans.avis.service;

import org.springframework.data.domain.Page;

import tn.esprit.artisans.avis.dto.NoteArtisanResponse;
import tn.esprit.artisans.avis.dto.NoteProduitResponse;
import tn.esprit.artisans.avis.dto.NoteResponse;
import tn.esprit.artisans.avis.entity.Avis;

public interface INoteService {

    /** Crée la ligne "note" du produit avant son premier avis. */
    void creerSiAbsente(Long produitId);

    /** Recalcule la moyenne du produit et prépare l'événement avis.publie (même transaction que l'avis). */
    void recalculer(Avis avis, boolean nouvelAvis);

    NoteResponse noteProduit(Long produitId);

    Page<NoteProduitResponse> notesDesProduits(String artisanId, int page, int size);

    NoteArtisanResponse noteArtisan(String artisanId);
}
