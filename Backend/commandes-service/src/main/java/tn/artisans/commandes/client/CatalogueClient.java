package tn.artisans.commandes.client;
import java.math.BigDecimal;
/** Contrat attendu du service Catalogue (à valider avec l'équipe). */
public interface CatalogueClient {
    record Produit(Long id, String nom, BigDecimal prix, int stock) {}
    Produit consulter(Long produitId);
    void reserver(Long produitId, int quantite);
}
