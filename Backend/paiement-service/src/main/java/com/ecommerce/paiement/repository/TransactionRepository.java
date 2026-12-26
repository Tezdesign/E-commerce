package com.ecommerce.paiement.repository;

import com.ecommerce.paiement.entity.StatutTransaction;
import com.ecommerce.paiement.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByCleIdempotence(String cleIdempotence);

    Optional<Transaction> findByReferenceExterne(String referenceExterne);

    /** Une commande est deja payee si une transaction reussie (ou remboursee en partie) existe. */
    boolean existsByCommandeIdAndStatutIn(String commandeId, Collection<StatutTransaction> statuts);

    /** La transaction payee d'une commande (au plus une, grace a la regle "une commande ne se paie qu'une fois"). */
    Optional<Transaction> findFirstByCommandeIdAndStatutIn(String commandeId, Collection<StatutTransaction> statuts);

    @Query("""
            select t from Transaction t
            where (:commandeId is null or t.commandeId = :commandeId)
              and (:clientId is null or t.clientId = :clientId)
              and (:statut is null or t.statut = :statut)
            """)
    Page<Transaction> rechercher(@Param("commandeId") String commandeId,
                                 @Param("clientId") String clientId,
                                 @Param("statut") StatutTransaction statut,
                                 Pageable pageable);
}
