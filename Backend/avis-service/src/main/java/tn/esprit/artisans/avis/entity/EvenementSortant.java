package tn.esprit.artisans.avis.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Boîte d'envoi (outbox) : l'événement est enregistré dans la même transaction que l'avis,
 * puis envoyé à RabbitMQ. Broker en panne : il reste ici et l'envoi est retenté.
 */
@Entity
@Table(name = "evenement_sortant")
public class EvenementSortant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Clé de routage, ex. avis.publie */
    @Column(nullable = false, length = 50)
    private String cle;

    /** JSON envoyé tel quel */
    @Column(nullable = false, length = 1000)
    private String contenu;

    @Column(name = "cree_le", nullable = false)
    private LocalDateTime creeLe = LocalDateTime.now();

    /** null tant que RabbitMQ n'a pas accusé réception */
    @Column(name = "publie_le")
    private LocalDateTime publieLe;

    protected EvenementSortant() {
    }

    public EvenementSortant(String cle, String contenu) {
        this.cle = cle;
        this.contenu = contenu;
    }

    public void marquerPublie() {
        this.publieLe = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getCle() { return cle; }
    public String getContenu() { return contenu; }
    public LocalDateTime getCreeLe() { return creeLe; }
    public LocalDateTime getPublieLe() { return publieLe; }
}
