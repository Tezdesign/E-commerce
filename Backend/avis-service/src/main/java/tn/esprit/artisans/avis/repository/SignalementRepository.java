package tn.esprit.artisans.avis.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.avis.entity.Signalement;
import tn.esprit.artisans.avis.entity.StatutSignalement;

public interface SignalementRepository extends JpaRepository<Signalement, Long> {

    interface Compte {
        Long getAvisId();
        long getNombre();
    }

    boolean existsByAvisIdAndClientId(Long avisId, String clientId);

    long countByAvisIdAndStatut(Long avisId, StatutSignalement statut);

    List<Signalement> findByAvisIdOrderByDateDesc(Long avisId);

    @Query("""
           SELECT s.avis.id AS avisId, COUNT(s) AS nombre FROM Signalement s
           WHERE s.avis.id IN :avisIds AND s.statut = tn.esprit.artisans.avis.entity.StatutSignalement.OUVERT
           GROUP BY s.avis.id
           """)
    List<Compte> compterOuverts(@Param("avisIds") Collection<Long> avisIds);

    List<Signalement> findByAvisIdAndStatut(Long avisId, StatutSignalement statut);

    void deleteByAvisId(Long avisId);
}
