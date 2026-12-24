package tn.esprit.catalogue.produit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProduitRepository extends JpaRepository<Produit, Long> {

	Page<Produit> findByStatut(Produit.Statut statut, Pageable page);

	Page<Produit> findByStatutAndCategorieId(Produit.Statut statut, Long categorieId, Pageable page);
}
