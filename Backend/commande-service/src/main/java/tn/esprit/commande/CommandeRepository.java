package tn.esprit.commande;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandeRepository extends JpaRepository<Commande, Long> {

	List<Commande> findByClientId(String clientId);
}
