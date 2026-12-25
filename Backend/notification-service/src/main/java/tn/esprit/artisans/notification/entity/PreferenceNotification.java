package tn.esprit.artisans.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Choix d'un utilisateur. Sans ligne dans cette table, les suggestions sont acceptées. */
@Entity
@Table(name = "preference_notification")
public class PreferenceNotification {

    @Id
    @Column(name = "utilisateur_id", length = 64)
    private String utilisateurId;

    @Column(nullable = false)
    private boolean suggestions = true;

    protected PreferenceNotification() {
    }

    public PreferenceNotification(String utilisateurId, boolean suggestions) {
        this.utilisateurId = utilisateurId;
        this.suggestions = suggestions;
    }

    public String getUtilisateurId() { return utilisateurId; }
    public boolean isSuggestions() { return suggestions; }
}
