package com.ecommerce.paiement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Remboursement total ou partiel d'une transaction (0..* par transaction). */
@Entity
@Table(name = "remboursements")
@Getter
@Setter
@NoArgsConstructor
public class Remboursement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal montant;

    @Column(nullable = false, length = 255)
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutRemboursement statut = StatutRemboursement.EFFECTUE;

    @Column(name = "date_remboursement", nullable = false)
    private LocalDateTime date;

    @PrePersist
    void avantInsertion() {
        if (date == null) {
            date = LocalDateTime.now();
        }
    }
}
