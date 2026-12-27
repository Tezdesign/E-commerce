package tn.esprit.artisans.avis.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Agrégat calculé à partir des avis publiés d'un produit. Lu à chaque fiche produit, donc stocké. */
@Entity
@Table(name = "note")
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "produit_id", nullable = false, unique = true)
    private Long produitId;

    /** null tant qu'il n'y a aucun avis (et non 0, qui serait une très mauvaise note). */
    private Double moyenne;

    @Column(name = "nombre_avis", nullable = false)
    private long nombreAvis;

    @Column(name = "date_mise_a_jour", nullable = false)
    private LocalDateTime dateMiseAJour = LocalDateTime.now();

    protected Note() {
    }

    public Note(Long produitId) {
        this.produitId = produitId;
    }

    /** Arrondie à 2 décimales. */
    public void mettreAJour(Double moyenne, long nombreAvis) {
        this.moyenne = moyenne == null ? null : Math.round(moyenne * 100) / 100.0;
        this.nombreAvis = nombreAvis;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getProduitId() { return produitId; }
    public Double getMoyenne() { return moyenne; }
    public long getNombreAvis() { return nombreAvis; }
    public LocalDateTime getDateMiseAJour() { return dateMiseAJour; }
}
