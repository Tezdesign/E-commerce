package tn.esprit.artisans.avis.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Signalement d'un avis inapproprié. Un utilisateur ne signale qu'une fois le même avis. */
@Entity
@Table(name = "signalement", uniqueConstraints = @UniqueConstraint(name = "uk_signalement_avis_client",
        columnNames = {"avis_id", "client_id"}))
public class Signalement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "avis_id", nullable = false)
    private Avis avis;

    @Column(name = "client_id", nullable = false, length = 64)
    private String clientId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private MotifSignalement motif;

    @Column(length = 500)
    private String precisions;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private StatutSignalement statut = StatutSignalement.OUVERT;

    @Column(name = "date_signalement", nullable = false)
    private LocalDateTime date = LocalDateTime.now();

    protected Signalement() {
    }

    public Signalement(Avis avis, String clientId, MotifSignalement motif, String precisions) {
        this.avis = avis;
        this.clientId = clientId;
        this.motif = motif;
        this.precisions = precisions;
    }

    public Long getId() { return id; }
    public Avis getAvis() { return avis; }
    public String getClientId() { return clientId; }
    public MotifSignalement getMotif() { return motif; }
    public String getPrecisions() { return precisions; }
    public StatutSignalement getStatut() { return statut; }
    public void setStatut(StatutSignalement statut) { this.statut = statut; }
    public LocalDateTime getDate() { return date; }
}
