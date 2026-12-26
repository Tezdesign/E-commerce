package tn.artisans.commandes.repository;
import tn.artisans.commandes.model.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface CommandeRepository extends JpaRepository<Commande, Long> {
    Page<Commande> findByClientId(String clientId, Pageable page);
    Page<Commande> findByClientIdAndStatut(String clientId, StatutCommande statut, Pageable page);
    Optional<Commande> findFirstByClientIdAndStatutAndLignesProduitId(String clientId, StatutCommande statut, Long produitId);
}
