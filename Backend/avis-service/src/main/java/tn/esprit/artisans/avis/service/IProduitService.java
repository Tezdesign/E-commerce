package tn.esprit.artisans.avis.service;

import java.util.Collection;
import java.util.Map;

import tn.esprit.artisans.avis.event.ProduitEvenement;

public interface IProduitService {

    /** Applique un événement du Catalogue ; cle = produit.cree, produit.modifie ou produit.supprime. */
    void appliquer(String cle, ProduitEvenement evenement);

    /** true si Catalogue a supprimé ou masqué ce produit (false s'il est inconnu d'Avis). */
    boolean estRetire(Long produitId);

    /** Noms des produits, pour l'affichage. */
    Map<Long, String> noms(Collection<Long> produitIds);
}
