package tn.esprit.artisans.avis.service;

import java.util.List;

import org.springframework.data.domain.Page;

import tn.esprit.artisans.avis.dto.AvisModification;
import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.SignalementRequest;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.Signalement;
import tn.esprit.artisans.avis.entity.StatutAvis;

public interface IAvisService {

    /** Publie un avis après avoir vérifié l'achat auprès de Commandes. */
    Avis publier(AvisRequest demande, Lecteur client);

    /** Avis visibles par tous, avec filtres facultatifs. */
    Page<Avis> lister(Long produitId, String artisanId, Integer note, TriAvis tri, int page, int size);

    Page<Avis> mesAvis(String clientId, int page, int size);

    Avis consulter(Long id, Lecteur lecteur);

    Avis modifier(Long id, AvisModification demande, Lecteur client);

    void supprimer(Long id, Lecteur lecteur);

    Signalement signaler(Long id, SignalementRequest demande, Lecteur lecteur);

    // Modération (administrateur)

    Page<Avis> parStatut(StatutAvis statut, int page, int size);

    List<Signalement> signalements(Long avisId);

    Avis moderer(Long id, StatutAvis decision);
}
