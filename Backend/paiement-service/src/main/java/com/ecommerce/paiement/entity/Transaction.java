package com.ecommerce.paiement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction de paiement : entite centrale du microservice.
 * commandeId et clientId sont de simples identifiants : le Paiement
 * ne connait pas les tables des services Commandes et Clients.
 */
@Entity
@Table(name = "transactions",
        uniqueConstraints = @UniqueConstraint(name = "uk_transaction_cle_idempotence",
                columnNames = "cle_idempotence"))
@Getter
@Setter
@NoArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "commande_id", nullable = false, length = 50)
    private String commandeId;

    @Column(name = "client_id", nullable = false, length = 50)
    private String clientId;

    /** Montant TTC en dinars tunisiens (3 decimales : millimes). */
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal montant;

    @Column(nullable = false, length = 3)
    private String devise = "TND";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MethodePaiement methode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutTransaction statut = StatutTransaction.EN_ATTENTE;

    @Column(name = "reference_externe", length = 50)
    private String referenceExterne;

    /** Cle envoyee par l'appelant : la meme cle ne cree jamais deux paiements. */
    @Column(name = "cle_idempotence", nullable = false, length = 100)
    private String cleIdempotence;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    @PrePersist
    void avantInsertion() {
        if (dateCreation == null) {
            dateCreation = LocalDateTime.now();
        }
        if (devise == null) {
            devise = "TND";
        }
    }
}
