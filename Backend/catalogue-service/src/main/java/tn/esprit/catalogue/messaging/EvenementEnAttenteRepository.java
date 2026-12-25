package tn.esprit.catalogue.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface EvenementEnAttenteRepository extends JpaRepository<EvenementEnAttente, Long> {

	List<EvenementEnAttente> findTop100ByOrderById();
}
