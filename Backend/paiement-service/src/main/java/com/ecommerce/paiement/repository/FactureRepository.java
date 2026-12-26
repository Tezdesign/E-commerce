package com.ecommerce.paiement.repository;

import com.ecommerce.paiement.entity.Facture;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FactureRepository extends JpaRepository<Facture, Long> {

    List<Facture> findByClientIdOrderByDateEmissionDesc(String clientId);

    List<Facture> findAllByOrderByDateEmissionDesc();
}
