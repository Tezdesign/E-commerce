package tn.esprit.artisans.notification.entity;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Modèle de message : texte avec des variables {{nom}} remplacées
 * par les données de l'événement. Un modèle sert à plusieurs notifications.
 */
@Entity
@Table(name = "modele_message")
public class ModeleMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // VARCHAR et non ENUM MySQL (voir README, "Ajouter un type")
    @Column(nullable = false, unique = true, length = 40)
    private TypeNotification code;

    @Column(name = "titre_modele", nullable = false, length = 150)
    private String titreModele;

    @Column(name = "contenu_modele", nullable = false, length = 1000)
    private String contenuModele;

    @Column(nullable = false)
    private boolean actif = true;

    @Column(name = "date_modification", nullable = false)
    private LocalDateTime dateModification;

    public ModeleMessage() {
    }

    public ModeleMessage(TypeNotification code, String titreModele, String contenuModele) {
        this.code = code;
        this.titreModele = titreModele;
        this.contenuModele = contenuModele;
    }

    @PrePersist
    @PreUpdate
    void horodater() {
        dateModification = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public TypeNotification getCode() { return code; }
    public void setCode(TypeNotification code) { this.code = code; }
    public String getTitreModele() { return titreModele; }
    public void setTitreModele(String titreModele) { this.titreModele = titreModele; }
    public String getContenuModele() { return contenuModele; }
    public void setContenuModele(String contenuModele) { this.contenuModele = contenuModele; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public LocalDateTime getDateModification() { return dateModification; }
}
