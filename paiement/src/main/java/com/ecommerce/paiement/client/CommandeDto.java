package com.ecommerce.paiement.client;

import java.math.BigDecimal;

/**
 * DTO de la commande renvoyee par le service Commandes (GET /commandes/{id}).
 * Les noms des champs doivent correspondre EXACTEMENT aux cles du JSON de Commandes.
 * Contrat suppose, a aligner a l'integration :
 * { "id": "CMD-1001", "clientId": "CLI-010", "montantTotal": 119.000, "statut": "EN_ATTENTE_PAIEMENT" }
 * Les autres cles eventuelles (lignes, dates...) sont ignorees.
 * statut est un String (et non un enum) pour qu'un statut inconnu ne casse pas le decodage.
 */
public record CommandeDto(
        String id,
        String clientId,
        BigDecimal montantTotal,
        String statut
) {
}
