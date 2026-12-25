package tn.esprit.artisans.notification.entity;

/**
 * Statut technique d'une notification (indépendant du champ "lue").
 * EN_ATTENTE : créée à la réception de l'événement, message pas encore généré.
 * DISPONIBLE : message généré, consultable par le destinataire.
 * ECHEC      : message impossible à générer (modèle absent/inactif, variable manquante).
 */
public enum StatutNotification {
    EN_ATTENTE,
    DISPONIBLE,
    ECHEC
}
