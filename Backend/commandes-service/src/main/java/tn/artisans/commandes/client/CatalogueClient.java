package tn.artisans.commandes.client;
import java.math.BigDecimal;
/** Contrat attendu du service Catalogue (à valider avec l'équipe). */
public interface CatalogueClient {
    record Produit(Long id, String nom, BigDecimal prix, int stock, String adresseAtelier) {}
    Produit consulter(Long produitId);
    void reserver(Long produitId, int quantite);
}
