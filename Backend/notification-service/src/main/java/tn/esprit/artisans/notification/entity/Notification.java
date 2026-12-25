package tn.esprit.artisans.notification.entity;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Notification destinée à un utilisateur (client, artisan ou livreur).
 *
 * destinataireId : identifiant Keycloak ("sub" du jeton), simple référence externe.
 * commandeId     : référence vers le service Commandes, sans clé étrangère.
 * (evenementId, destinataireId) est unique : un même événement reçu deux fois
 * ne crée jamais deux notifications pour la même personne (idempotence).
 */
@Entity
@Table(name = "notification",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_evenement_destinataire",
                columnNames = {"evenement_id", "destinataire_id"}),
        indexes = @Index(name = "idx_notification_destinataire", columnList = "destinataire_id, lue"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "destinataire_id", nullable = false, length = 64)
    private String destinataireId;

    @Column(name = "commande_id")
    private Long commandeId;

    @Column(name = "evenement_id", nullable = false, length = 64)
    private String evenementId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR et non ENUM MySQL (voir README, "Ajouter un type")
    @Column(name = "type_notification", nullable = false, length = 40)
    private TypeNotification type;

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(nullable = false, length = 1000)
    private String contenu;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutNotification statut = StatutNotification.EN_ATTENTE;

    @Column(name = "motif_echec", length = 255)
    private String motifEchec;

    @Column(nullable = false)
    private boolean lue = false;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    @Column(name = "date_lecture")
    private LocalDateTime dateLecture;

    /** Modèle utilisé pour générer le message (facultatif : absent en cas d'échec). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modele_id")
    private ModeleMessage modele;

    /** Données reçues avec l'événement, conservées pour pouvoir relancer une notification en échec. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "notification_variable", joinColumns = @JoinColumn(name = "notification_id"))
    @MapKeyColumn(name = "cle", length = 50)
    @Column(name = "valeur", length = 500)
    private Map<String, String> variables = new HashMap<>();

    @PrePersist
    void horodater() {
        if (dateCreation == null) {
            dateCreation = LocalDateTime.now();
        }
    }

    public void marquerLue() {
        if (!lue) {
            lue = true;
            dateLecture = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public String getDestinataireId() { return destinataireId; }
    public void setDestinataireId(String destinataireId) { this.destinataireId = destinataireId; }
    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long commandeId) { this.commandeId = commandeId; }
    public String getEvenementId() { return evenementId; }
    public void setEvenementId(String evenementId) { this.evenementId = evenementId; }
    public TypeNotification getType() { return type; }
    public void setType(TypeNotification type) { this.type = type; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
    public StatutNotification getStatut() { return statut; }
    public void setStatut(StatutNotification statut) { this.statut = statut; }
    public String getMotifEchec() { return motifEchec; }
    public void setMotifEchec(String motifEchec) { this.motifEchec = motifEchec; }
    public boolean isLue() { return lue; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public LocalDateTime getDateLecture() { return dateLecture; }
    public ModeleMessage getModele() { return modele; }
    public void setModele(ModeleMessage modele) { this.modele = modele; }
    public Map<String, String> getVariables() { return variables; }
    public void setVariables(Map<String, String> variables) { this.variables = variables; }
}
