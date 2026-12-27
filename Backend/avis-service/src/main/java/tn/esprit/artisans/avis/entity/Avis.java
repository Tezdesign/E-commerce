package tn.esprit.artisans.avis.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Avis d'un client sur un produit qu'il a reçu.
 *
 * clientId   : identifiant Keycloak ("sub" du jeton).
 * produitId  : référence vers Catalogue ; commandeId : référence vers Commandes.
 *              Simples identifiants, sans clé étrangère vers une autre base (chapitre 3).
 * (clientId, produitId) est unique : un seul avis par client et par produit.
 */
@Entity
@Table(name = "avis",
        uniqueConstraints = @UniqueConstraint(name = "uk_avis_client_produit", columnNames = {"client_id", "produit_id"}),
        indexes = @Index(name = "idx_avis_produit_statut", columnList = "produit_id, statut"))
public class Avis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "produit_id", nullable = false)
    private Long produitId;

    @Column(name = "client_id", nullable = false, length = 64)
    private String clientId;

    /** Nom affiché avec l'avis, copié du jeton au moment de la publication. */
    @Column(name = "client_nom", nullable = false, length = 100)
    private String clientNom;

    @Column(name = "commande_id")
    private Long commandeId;

    @Column(nullable = false)
    private int note;

    @Column(length = 120)
    private String titre;

    @Column(nullable = false, length = 2000)
    private String commentaire;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR et non ENUM MySQL : ajouter un statut ne casse pas la table
    @Column(nullable = false, length = 20)
    private StatutAvis statut = StatutAvis.PUBLIE;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    @Column(name = "date_modification")
    private LocalDateTime dateModification;

    protected Avis() {
    }

    public Avis(Long produitId, String clientId, String clientNom, Long commandeId,
                int note, String titre, String commentaire) {
        this.produitId = produitId;
        this.clientId = clientId;
        this.clientNom = clientNom;
        this.commandeId = commandeId;
        this.note = note;
        this.titre = titre;
        this.commentaire = commentaire;
    }

    public void modifier(int note, String titre, String commentaire) {
        this.note = note;
        this.titre = titre;
        this.commentaire = commentaire;
        this.dateModification = LocalDateTime.now();
    }

    public boolean estDe(String utilisateurId) {
        return clientId.equals(utilisateurId);
    }

    public Long getId() { return id; }
    public Long getProduitId() { return produitId; }
    public String getClientId() { return clientId; }
    public String getClientNom() { return clientNom; }
    public Long getCommandeId() { return commandeId; }
    public int getNote() { return note; }
    public String getTitre() { return titre; }
    public String getCommentaire() { return commentaire; }
    public StatutAvis getStatut() { return statut; }
    public void setStatut(StatutAvis statut) { this.statut = statut; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
    public LocalDateTime getDateModification() { return dateModification; }
}
