package com.example.demo.livraison.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import com.example.demo.livraison.Domain.Livreur;
import com.example.demo.livraison.Domain.StatutLivreur;

public interface LivreurRepository extends JpaRepository<Livreur, Long>{
   
    boolean existsByTelephone(String telephone);

  
    boolean existsByTelephoneAndIdNot(String telephone, Long id);


    List<Livreur> findByStatut(StatutLivreur statut);

    long countByStatut(StatutLivreur statut);

    @Modifying
    @Transactional
    @Query("update Livreur l set l.compteId = :id where lower(l.compte) = lower(:compte) "
            + "and (l.compteId is null or l.compteId <> :id)")
    int retenirCompteId(@Param("compte") String compte, @Param("id") String id);
}
