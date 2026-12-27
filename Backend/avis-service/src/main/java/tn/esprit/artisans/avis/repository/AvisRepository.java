package tn.esprit.artisans.avis.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.StatutAvis;

public interface AvisRepository extends JpaRepository<Avis, Long> {

    /** Résultat d'un calcul de moyenne (moyenne = null s'il n'y a aucun avis). */
    interface Statistiques {
        Double getMoyenne();
        long getNombre();
    }

    /** Nombre d'avis pour une note donnée. */
    interface Repartition {
        int getNote();
        long getNombre();
    }

    boolean existsByClientIdAndProduitId(String clientId, Long produitId);

    Page<Avis> findByClientId(String clientId, Pageable pageable);

    Page<Avis> findByStatut(StatutAvis statut, Pageable pageable);

    long countByStatut(StatutAvis statut);

    /** Verrouille la ligne : deux signalements ou décisions simultanés passent l'un après l'autre. */
    @Query(value = "SELECT * FROM avis WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Avis> findByIdPourModification(@Param("id") Long id);

    /** Avis visibles par tous : publiés, et dont le produit n'a pas été retiré du Catalogue. */
    @Query("""
           SELECT a FROM Avis a
           WHERE a.statut = tn.esprit.artisans.avis.entity.StatutAvis.PUBLIE
             AND (:produitId IS NULL OR a.produitId = :produitId)
             AND (:note IS NULL OR a.note = :note)
             AND (:artisanId IS NULL OR EXISTS (
                    SELECT p.produitId FROM ProduitReference p
                    WHERE p.produitId = a.produitId AND p.artisanId = :artisanId))
             AND NOT EXISTS (
                    SELECT r.produitId FROM ProduitReference r
                    WHERE r.produitId = a.produitId AND r.actif = false)
           """)
    Page<Avis> rechercherPublies(@Param("produitId") Long produitId, @Param("artisanId") String artisanId,
                                 @Param("note") Integer note, Pageable pageable);

    @Query("""
           SELECT AVG(a.note) AS moyenne, COUNT(a) AS nombre FROM Avis a
           WHERE a.produitId = :produitId AND a.statut = tn.esprit.artisans.avis.entity.StatutAvis.PUBLIE
           """)
    Statistiques statistiquesProduit(@Param("produitId") Long produitId);

    @Query("""
           SELECT AVG(a.note) AS moyenne, COUNT(a) AS nombre FROM Avis a, ProduitReference p
           WHERE p.produitId = a.produitId AND p.artisanId = :artisanId AND p.actif = true
             AND a.statut = tn.esprit.artisans.avis.entity.StatutAvis.PUBLIE
           """)
    Statistiques statistiquesArtisan(@Param("artisanId") String artisanId);

    @Query("""
           SELECT a.note AS note, COUNT(a) AS nombre FROM Avis a
           WHERE a.produitId = :produitId AND a.statut = tn.esprit.artisans.avis.entity.StatutAvis.PUBLIE
           GROUP BY a.note
           """)
    List<Repartition> repartition(@Param("produitId") Long produitId);
}
