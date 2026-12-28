package tn.artisans.commandes.model;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
@Entity @Getter @Setter
public class Commande {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Version private Long version;
    private String clientId;
    @Enumerated(EnumType.STRING) private StatutCommande statut = StatutCommande.EN_ATTENTE_PAIEMENT;
    @Column(precision = 38, scale = 3) private BigDecimal montantTotal;
    private String adresseLivraison;
    // Atelier de l'artisan, repris du produit à la validation
    private String adresseCollecte;
    private String destinataireNom;
    private String destinataireTelephone;
    // Posé par Livraison : le colis est parti, la commande ne s'annule plus.
    // Boolean et non boolean : la colonne reste vide sur les commandes déjà enregistrées.
    private Boolean colisCollecte;
    private LocalDateTime dateCreation = LocalDateTime.now();
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JoinColumn(name = "commande_id")
    private List<LigneCommande> lignes = new ArrayList<>();
}
