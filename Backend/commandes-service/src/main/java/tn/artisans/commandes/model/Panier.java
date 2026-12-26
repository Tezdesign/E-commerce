package tn.artisans.commandes.model;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
@Entity @Getter @Setter
public class Panier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Version private Long version; // empêche la double validation
    private String clientId;
    @Enumerated(EnumType.STRING) private StatutPanier statut = StatutPanier.ACTIF;
    private LocalDateTime dateCreation = LocalDateTime.now();
    private LocalDateTime dateMiseAJour = LocalDateTime.now();
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "panier_id")
    private List<LigneCommande> lignes = new ArrayList<>();
}
