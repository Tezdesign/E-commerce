package tn.esprit.artisans.avis.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.avis.entity.Note;

public interface NoteRepository extends JpaRepository<Note, Long> {

    Optional<Note> findByProduitId(Long produitId);

    boolean existsByProduitId(Long produitId);

    /**
     * Verrou : deux avis publiés en même temps sur un produit recalculent la moyenne l'un après l'autre.
     * En SQL : avec @Lock, Hibernate écrit « for update of n », que MariaDB (XAMPP) refuse.
     */
    @Query(value = "SELECT * FROM note WHERE produit_id = :produitId FOR UPDATE", nativeQuery = true)
    Optional<Note> findPourCalcul(@Param("produitId") Long produitId);
}
