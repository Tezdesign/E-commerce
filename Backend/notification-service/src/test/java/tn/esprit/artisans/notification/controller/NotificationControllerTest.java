package tn.esprit.artisans.notification.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.event.EvenementMetier;
import tn.esprit.artisans.notification.service.INotificationService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private INotificationService service;

    private static JwtRequestPostProcessor utilisateur(String sub) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_user"));
    }

    private static JwtRequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1")).authorities(new SimpleGrantedAuthority("ROLE_admin"));
    }

    private Notification notificationPour(String destinataireId, String evenementId) {
        return service.traiterEvenement(new EvenementMetier(evenementId, TypeNotification.COMMANDE_PAYEE,
                List.of(destinataireId), 1L, Map.of("numeroCommande", "CMD-1"), null)).get(0);
    }

    @Test
    void sansJetonRenvoie401() throws Exception {
        mvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthEstPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void lUtilisateurVoitSesNotifications() throws Exception {
        notificationPour("client-1", "evt-c1");
        notificationPour("client-2", "evt-c2");

        mvc.perform(get("/api/notifications/me").with(utilisateur("client-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].titre").value("Paiement confirmé"))
                .andExpect(jsonPath("$.content[0].lue").value(false));
    }

    @Test
    void lUtilisateurNePeutPasLireLaNotificationDUnAutre() throws Exception {
        Notification autre = notificationPour("client-2", "evt-autre");

        mvc.perform(get("/api/notifications/" + autre.getId()).with(utilisateur("client-1")))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/notifications/" + autre.getId() + "/lire").with(utilisateur("client-1")))
                .andExpect(status().isNotFound());
    }

    @Test
    void marquerCommeLue() throws Exception {
        Notification n = notificationPour("client-1", "evt-lire");

        mvc.perform(patch("/api/notifications/" + n.getId() + "/lire").with(utilisateur("client-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lue").value(true))
                .andExpect(jsonPath("$.dateLecture").isNotEmpty());
        mvc.perform(get("/api/notifications/me/non-lues/count").with(utilisateur("client-1")))
                .andExpect(jsonPath("$.nonLues").value(0));
    }

    @Test
    void lesModelesSontReservesALAdmin() throws Exception {
        mvc.perform(get("/api/modeles").with(utilisateur("client-1"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/modeles").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(TypeNotification.values().length));
    }

    @Test
    void creerUnModeleDejaExistantRenvoie409() throws Exception {
        String corps = """
                {"code":"COMMANDE_PAYEE","titreModele":"Titre","contenuModele":"Contenu"}
                """;
        mvc.perform(post("/api/modeles").with(admin()).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isConflict());
    }

    @Test
    void creerUnModeleInvalideRenvoie400() throws Exception {
        String corps = """
                {"code":"COMMANDE_PAYEE","titreModele":"","contenuModele":"Contenu"}
                """;
        mvc.perform(post("/api/modeles").with(admin()).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isBadRequest());
    }

    @Test
    void lAdminRechercheLesNotificationsEnEchec() throws Exception {
        service.traiterEvenement(new EvenementMetier("evt-echec", TypeNotification.COMMANDE_PAYEE,
                List.of("client-9"), 1L, Map.of(), null));

        mvc.perform(get("/api/notifications").param("statut", "ECHEC").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].motifEchec").isNotEmpty());
        mvc.perform(get("/api/notifications").with(utilisateur("client-9")))
                .andExpect(status().isForbidden());
    }

    @Test
    void preferencesAccepteesParDefautPuisRefusees() throws Exception {
        mvc.perform(get("/api/notifications/me/preferences")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications/me/preferences").with(utilisateur("client-1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.suggestions").value(true));
        mvc.perform(put("/api/notifications/me/preferences").with(utilisateur("client-1"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"suggestions\":false}")).andExpect(status().isOk());
        mvc.perform(get("/api/notifications/me/preferences").with(utilisateur("client-1")))
                .andExpect(jsonPath("$.suggestions").value(false));
        mvc.perform(get("/api/notifications/me/preferences").with(utilisateur("client-2")))
                .andExpect(jsonPath("$.suggestions").value(true));
        mvc.perform(put("/api/notifications/me/preferences").with(utilisateur("client-1"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
    }
}
