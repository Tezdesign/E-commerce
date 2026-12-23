package tn.esprit.commande.client;

import java.math.BigDecimal;

// Les champs utiles de GET /produits/{id} du Catalogue : le reste du JSON est ignore
public record ProduitDto(Long id, String nom, BigDecimal prix, String statut, int quantiteDisponible) {
}
