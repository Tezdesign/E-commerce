package com.ecommerce.commandesmock;

import java.math.BigDecimal;

/** Meme forme JSON que CommandeDto cote Paiement. */
public record Commande(String id, String clientId, BigDecimal montantTotal, String statut) {
}
