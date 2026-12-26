package com.ecommerce.paiement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Facture emise pour une transaction reussie (0..1 par transaction). */
@Entity
@Table(name = "factures")
@Getter
@Setter
@NoArgsConstructor
public class Facture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String numero;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true)
    private Transaction transaction;

    @Column(name = "commande_id", nullable = false, length = 50)
    private String commandeId;

    @Column(name = "client_id", nullable = false, length = 50)
    private String clientId;

    @Column(name = "montant_ht", nullable = false, precision = 12, scale = 3)
    private BigDecimal montantHT;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal tva;

    @Column(name = "montant_ttc", nullable = false, precision = 12, scale = 3)
    private BigDecimal montantTTC;

    @Column(name = "date_emission", nullable = false)
    private LocalDateTime dateEmission;
}
