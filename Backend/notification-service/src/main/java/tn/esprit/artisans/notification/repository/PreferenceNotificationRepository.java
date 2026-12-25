package tn.esprit.artisans.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.artisans.notification.entity.PreferenceNotification;

public interface PreferenceNotificationRepository extends JpaRepository<PreferenceNotification, String> {

    boolean existsByUtilisateurIdAndSuggestionsFalse(String utilisateurId);
}
