package com.ecommerce.paiement.repository;

import com.ecommerce.paiement.entity.Remboursement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface RemboursementRepository extends JpaRepository<Remboursement, Long> {

    List<Remboursement> findByTransactionIdOrderByDateAsc(Long transactionId);

    Optional<Remboursement> findByIdAndTransactionId(Long id, Long transactionId);

    @Query("select coalesce(sum(r.montant), 0) from Remboursement r where r.transaction.id = :transactionId")
    BigDecimal totalRembourse(@Param("transactionId") Long transactionId);
}
