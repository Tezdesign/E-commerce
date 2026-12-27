package tn.esprit.artisans.avis.entity;

/**
 * PUBLIE        : visible par tous, compte dans la moyenne.
 * EN_MODERATION : trop de signalements, caché en attendant la décision d'un administrateur.
 * MASQUE        : retiré par un administrateur.
 */
public enum StatutAvis {
    PUBLIE, EN_MODERATION, MASQUE
}
