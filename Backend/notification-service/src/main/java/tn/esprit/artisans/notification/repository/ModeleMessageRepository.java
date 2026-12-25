package tn.esprit.artisans.notification.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.entity.TypeNotification;

public interface ModeleMessageRepository extends JpaRepository<ModeleMessage, Long> {

    Optional<ModeleMessage> findByCode(TypeNotification code);

    boolean existsByCode(TypeNotification code);

    boolean existsByCodeAndIdNot(TypeNotification code, Long id);

    long countByActifTrue();
}
