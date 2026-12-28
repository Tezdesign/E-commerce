package tn.esprit.artisans.avis.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Copie locale du strict nécessaire sur un produit, alimentée par les événements du Catalogue (I-7).
 * Avis connaît ainsi l'artisan et le nom d'un produit sans jamais appeler Catalogue ni lire sa base.
 */
@Entity
@Table(name = "produit_reference")
public class ProduitReference {

    @Id
    @Column(name = "produit_id")
    private Long produitId;

    @Column(length = 200)
    private String nom;

    @Column(name = "artisan_id", length = 64)
    private String artisanId;

    /** false : produit supprimé ou masqué dans Catalogue, ses avis ne sont plus affichés. */
    @Column(nullable = false)
    private boolean actif = true;

    /** Date du dernier événement appliqué : un événement plus ancien, reçu en retard, est ignoré. */
    @Column(name = "dernier_evenement_at", nullable = false)
    private Instant dernierEvenementAt;

    protected ProduitReference() {
    }

    public ProduitReference(Long produitId) {
        this.produitId = produitId;
    }

    public Long getProduitId() { return produitId; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getArtisanId() { return artisanId; }
    public void setArtisanId(String artisanId) { this.artisanId = artisanId; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public Instant getDernierEvenementAt() { return dernierEvenementAt; }
    public void setDernierEvenementAt(Instant date) { this.dernierEvenementAt = date; }
}
