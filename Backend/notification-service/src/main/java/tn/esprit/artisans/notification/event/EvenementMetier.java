package tn.esprit.artisans.notification.event;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import tn.esprit.artisans.notification.entity.TypeNotification;

/**
 * Contrat JSON des événements reçus par RabbitMQ (exchange "ecommerce.events").
 * À respecter par les services producteurs (Commandes, Livraison...).
 *
 * Exemple :
 * {
 *   "evenementId": "5b1c8e0a-...",
 *   "type": "COMMANDE_PAYEE",
 *   "destinataireIds": ["<sub Keycloak du client>"],
 *   "commandeId": 154,
 *   "donnees": { "numeroCommande": "CMD-154" },
 *   "dateEvenement": "2026-12-19T10:15:00Z"
 * }
 */
public record EvenementMetier(
        String evenementId,
        TypeNotification type,
        List<String> destinataireIds,
        Long commandeId,
        Map<String, String> donnees,
        Instant dateEvenement) {
}
