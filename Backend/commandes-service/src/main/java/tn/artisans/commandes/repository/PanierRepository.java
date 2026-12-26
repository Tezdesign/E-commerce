package tn.artisans.commandes.repository;
import tn.artisans.commandes.model.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PanierRepository extends JpaRepository<Panier, Long> {
    Optional<Panier> findFirstByClientIdAndStatut(String clientId, StatutPanier statut);
}
