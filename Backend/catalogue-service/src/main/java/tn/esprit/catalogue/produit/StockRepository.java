package tn.esprit.catalogue.produit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {

	Optional<Stock> findByProduitId(Long produitId);

	List<Stock> findByProduitIdIn(Collection<Long> produitIds);

	// Anti-survente : verification et mise a jour en une seule instruction SQL (0 ligne = stock insuffisant)
	@Modifying(clearAutomatically = true)
	@Query("""
			update Stock s set s.quantiteDisponible = s.quantiteDisponible + :delta, s.version = s.version + 1
			where s.produitId = :produitId and s.quantiteDisponible + :delta >= 0""")
	int ajuster(@Param("produitId") Long produitId, @Param("delta") int delta);
}
