package tn.esprit.artisans.avis.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.avis.entity.EvenementSortant;

public interface EvenementSortantRepository extends JpaRepository<EvenementSortant, Long> {

    List<EvenementSortant> findTop100ByPublieLeIsNullOrderById();

    List<EvenementSortant> findTop10ByOrderByIdDesc();

    long countByPublieLeIsNull();

    @Modifying
    @Query("DELETE FROM EvenementSortant e WHERE e.publieLe < :limite")
    int purger(@Param("limite") LocalDateTime limite);
}
