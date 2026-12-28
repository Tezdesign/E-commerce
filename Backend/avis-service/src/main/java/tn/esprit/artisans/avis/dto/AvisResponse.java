package tn.esprit.artisans.avis.dto;

import java.time.OffsetDateTime;

import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.StatutAvis;

/**
 * Ce que l'API renvoie : on n'expose jamais directement l'entité JPA.
 * clientId et commandeId (données personnelles) ne sont remplis que pour l'auteur et l'administrateur,
 * signalementsOuverts que pour l'administrateur.
 */
public record AvisResponse(
        Long id,
        Long produitId,
        String produitNom,
        String auteur,
        boolean deMoi,
        int note,
        String titre,
        String commentaire,
        StatutAvis statut,
        OffsetDateTime dateCreation,
        OffsetDateTime dateModification,
        String clientId,
        Long commandeId,
        Long signalementsOuverts) {

    public static AvisResponse from(Avis a, String produitNom, Lecteur lecteur, Long signalementsOuverts) {
        boolean deMoi = a.estDe(lecteur.id());
        boolean prive = deMoi || lecteur.admin();
        return new AvisResponse(a.getId(), a.getProduitId(), produitNom, a.getClientNom(), deMoi,
                a.getNote(), a.getTitre(), a.getCommentaire(), a.getStatut(),
                Dates.avecFuseau(a.getDateCreation()), Dates.avecFuseau(a.getDateModification()),
                prive ? a.getClientId() : null, prive ? a.getCommandeId() : null,
                lecteur.admin() ? signalementsOuverts : null);
    }
}
