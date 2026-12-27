package tn.esprit.artisans.avis.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.avis.dto.NoteProduitResponse;
import tn.esprit.artisans.avis.entity.ProduitReference;

public interface ProduitReferenceRepository extends JpaRepository<ProduitReference, Long> {

    @Query("""
           SELECT new tn.esprit.artisans.avis.dto.NoteProduitResponse(
                    p.produitId, p.nom, p.artisanId, n.moyenne, COALESCE(n.nombreAvis, 0L))
           FROM ProduitReference p LEFT JOIN Note n ON n.produitId = p.produitId
           WHERE p.actif = true AND (:artisanId IS NULL OR p.artisanId = :artisanId)
           ORDER BY p.nom, p.produitId
           """)
    Page<NoteProduitResponse> notesDesProduits(@Param("artisanId") String artisanId, Pageable pageable);
}
