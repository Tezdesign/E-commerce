package tn.esprit.artisans.avis.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import tn.esprit.artisans.avis.event.ProduitEvenement;
import tn.esprit.artisans.avis.service.IProduitService;
import tn.esprit.artisans.avis.simulation.CommandesSimulees;

/** L'API de bout en bout : codes HTTP de la fiche, rôles, règles métier. Chaque test repart d'une base vide. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AvisControllerTest {

    private static final long VASE = 501;
    private static final long TAPIS = 502;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CommandesSimulees commandes;
    @Autowired
    private IProduitService produits;

    @BeforeEach
    void produitsEtAchats() {
        commandes.setEnPanne(false);
        catalogue("produit.cree", VASE, "Vase", "artisan-1");
        catalogue("produit.cree", TAPIS, "Tapis", "artisan-2");
        for (String client : new String[] {"c1", "c2", "c3"}) {
            commandes.livrer(client, VASE);
            commandes.livrer(client, TAPIS);
        }
    }

    // ---------------- Publier ----------------

    @Test
    void publierUnAvisRenvoie201EtMetAJourLaNote() throws Exception {
        publier("c1", VASE, 5).andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.statut").value("PUBLIE"))
                .andExpect(jsonPath("$.produitNom").value("Vase"))
                .andExpect(jsonPath("$.auteur").value("Amira B."))
                .andExpect(jsonPath("$.deMoi").value(true))
                .andExpect(jsonPath("$.commandeId").isNumber());
        publier("c2", VASE, 4).andExpect(status().isCreated());

        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(4.5))
                .andExpect(jsonPath("$.nombreAvis").value(2))
                .andExpect(jsonPath("$.repartition['5']").value(1))
                .andExpect(jsonPath("$.repartition['1']").value(0));
    }

    @Test
    void sansJeton401EtArtisan403() throws Exception {
        String corps = corps(VASE, 5);
        mvc.perform(json(post("/api/avis"), corps)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/avis"), corps).with(role("a1", "ARTISAN"))).andExpect(status().isForbidden());
    }

    @Test
    void produitNonRecu403() throws Exception {
        publier("inconnu", VASE, 5).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Seul un client qui a reçu ce produit peut donner son avis"));
        noteDe(VASE).andExpect(jsonPath("$.nombreAvis").value(0)).andExpect(jsonPath("$.moyenne").isEmpty());
    }

    @Test
    void deuxiemeAvisSurLeMemeProduit409() throws Exception {
        publier("c1", VASE, 5).andExpect(status().isCreated());
        publier("c1", VASE, 1).andExpect(status().isConflict());
        publier("c1", TAPIS, 1).andExpect(status().isCreated());
    }

    @Test
    void demandeInvalide400() throws Exception {
        publier("c1", VASE, 6).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("note : La note va de 1 à 5"));
        publier("c1", VASE, 0).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/avis"), "{\"produitId\":501,\"note\":4,\"commentaire\":\"  \"}").with(client("c1")))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/avis"), "pas du json").with(client("c1"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/avis").param("note", "9")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/avis").param("tri", "clientId")).andExpect(status().isBadRequest());
    }

    @Test
    void commandesEnPanne503MaisLaLectureContinue() throws Exception {
        publier("c1", VASE, 5);
        commandes.setEnPanne(true);
        publier("c2", VASE, 5).andExpect(status().isServiceUnavailable()).andExpect(header().exists("Retry-After"));
        mvc.perform(get("/api/avis").param("produitId", "501")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ---------------- Lire ----------------

    @Test
    void laListePubliqueNeMontrePasLesDonneesPersonnelles() throws Exception {
        publier("c1", VASE, 5);
        mvc.perform(get("/api/avis").param("produitId", "501")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].auteur").value("Amira B."))
                .andExpect(jsonPath("$.content[0].clientId").isEmpty())
                .andExpect(jsonPath("$.content[0].commandeId").isEmpty());
    }

    @Test
    void filtresEtTri() throws Exception {
        publier("c1", VASE, 2);
        publier("c2", VASE, 5);
        publier("c1", TAPIS, 3);
        mvc.perform(get("/api/avis").param("artisanId", "artisan-1")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/avis").param("note", "3")).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/avis").param("tri", "MOINS_BONNES_NOTES").param("size", "1"))
                .andExpect(jsonPath("$.content[0].note").value(2)).andExpect(jsonPath("$.totalPages").value(3));
        mvc.perform(get("/api/artisans/artisan-1/note")).andExpect(jsonPath("$.moyenne").value(3.5));
        mvc.perform(get("/api/produits/notes").param("artisanId", "artisan-2"))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].moyenne").value(3.0));
    }

    @Test
    void produitOuAvisInconnu404() throws Exception {
        mvc.perform(get("/api/produits/999999/note")).andExpect(status().isNotFound());
        mvc.perform(get("/api/avis/999999")).andExpect(status().isNotFound());
    }

    // ---------------- Modifier, supprimer ----------------

    @Test
    void seulLAuteurModifieSonAvis() throws Exception {
        int id = idDe(publier("c1", VASE, 5));
        String corps = "{\"note\":2,\"titre\":\"Déçu\",\"commentaire\":\"Il s'est fissuré\"}";
        mvc.perform(json(put("/api/avis/" + id), corps).with(client("c2"))).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/avis/" + id), corps).with(client("c1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.note").value(2)).andExpect(jsonPath("$.dateModification").isNotEmpty());
        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(2.0));
    }

    @Test
    void lAuteurEtLAdminSuppriment() throws Exception {
        int id1 = idDe(publier("c1", VASE, 5));
        int id2 = idDe(publier("c2", VASE, 1));
        mvc.perform(delete("/api/avis/" + id1).with(client("c2"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/avis/" + id1).with(client("c1"))).andExpect(status().isNoContent());
        signaler(id2, "c3").andExpect(status().isCreated()); // les signalements partent avec l'avis
        mvc.perform(delete("/api/avis/" + id2).with(admin())).andExpect(status().isNoContent());
        noteDe(VASE).andExpect(jsonPath("$.nombreAvis").value(0)).andExpect(jsonPath("$.moyenne").isEmpty());
    }

    // ---------------- Signaler, modérer ----------------

    @Test
    void troisSignalementsMettentLAvisEnModerationPuisLAdminDecide() throws Exception {
        int id = idDe(publier("c1", VASE, 1));
        publier("c2", VASE, 5);
        signaler(id, "c1").andExpect(status().isForbidden()); // son propre avis
        signaler(id, "s1").andExpect(status().isCreated());
        signaler(id, "s1").andExpect(status().isConflict());
        signaler(id, "s2").andExpect(status().isCreated());
        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(3.0));
        signaler(id, "s3").andExpect(status().isCreated());

        // Caché du public, sorti de la moyenne, mais visible par son auteur
        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(5.0));
        mvc.perform(get("/api/avis/" + id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/avis/" + id).with(client("c1"))).andExpect(status().isOk());
        mvc.perform(get("/api/avis/moderation").with(admin()))
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].signalementsOuverts").value(3));

        // Republié : les signalements sont clos, un nouveau ne suffit pas à le cacher
        statut(id, "PUBLIE").andExpect(status().isOk());
        signaler(id, "s4").andExpect(status().isCreated());
        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(3.0));

        statut(id, "MASQUE").andExpect(status().isOk());
        noteDe(VASE).andExpect(jsonPath("$.moyenne").value(5.0));
        mvc.perform(get("/api/avis/" + id + "/signalements").with(admin()))
                .andExpect(jsonPath("$.length()").value(4)).andExpect(jsonPath("$[0].statut").value("ACCEPTE"));
    }

    @Test
    void onNeContournePasLaModerationEnSupprimantPuisRepubliant() throws Exception {
        int id = idDe(publier("c1", VASE, 1));
        statut(id, "MASQUE");
        mvc.perform(delete("/api/avis/" + id).with(client("c1"))).andExpect(status().isForbidden());
        publier("c1", VASE, 1).andExpect(status().isConflict());
        mvc.perform(json(put("/api/avis/" + id), "{\"note\":3,\"commentaire\":\"Corrigé\"}").with(client("c1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("MASQUE"));
    }

    @Test
    void laModerationEstReserveeALAdmin() throws Exception {
        int id = idDe(publier("c1", VASE, 5));
        mvc.perform(get("/api/avis/moderation").with(client("c1"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/avis/moderation")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/avis/" + id + "/signalements").with(client("c1"))).andExpect(status().isForbidden());
        mvc.perform(json(patch("/api/avis/" + id + "/statut"), "{\"statut\":\"MASQUE\"}").with(role("a", "ARTISAN")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/simulation").with(client("c1"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/simulation").with(admin())).andExpect(status().isOk());
    }

    // ---------------- Produit retiré ----------------

    @Test
    void lesAvisDUnProduitSupprimeSontCachesPuisReviennent() throws Exception {
        publier("c1", VASE, 5);
        catalogue("produit.supprime", VASE, null, null);
        mvc.perform(get("/api/avis").param("produitId", "501")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/produits/501/note")).andExpect(status().isNotFound());
        publier("c2", VASE, 5).andExpect(status().isConflict());

        catalogue("produit.modifie", VASE, "Vase bleu", "artisan-1");
        mvc.perform(get("/api/avis").param("produitId", "501")).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void santeEtSwaggerSontPublics() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.avis.status").value("UP"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void laConnexionDeDemonstrationNExistePasHorsDuProfilDemo() throws Exception {
        mvc.perform(post("/api/demo/jeton/admin")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/demo/jeton/admin").with(admin())).andExpect(status().isForbidden());
    }

    // ---------------- Aides ----------------

    private void catalogue(String cle, long id, String nom, String artisanId) {
        produits.appliquer(cle, new ProduitEvenement("e", Instant.now(), id, nom, artisanId, "ACTIF"));
    }

    private ResultActions publier(String client, long produitId, int note) throws Exception {
        return mvc.perform(json(post("/api/avis"), corps(produitId, note)).with(client(client)));
    }

    private ResultActions signaler(int id, String utilisateur) throws Exception {
        return mvc.perform(json(post("/api/avis/" + id + "/signalements"), "{\"motif\":\"HORS_SUJET\"}")
                .with(client(utilisateur)));
    }

    private ResultActions statut(int id, String statut) throws Exception {
        return mvc.perform(json(patch("/api/avis/" + id + "/statut"), "{\"statut\":\"" + statut + "\"}").with(admin()));
    }

    private ResultActions noteDe(long produitId) throws Exception {
        return mvc.perform(get("/api/produits/" + produitId + "/note")).andExpect(status().isOk());
    }

    private static int idDe(ResultActions reponse) throws Exception {
        return JsonPath.read(reponse.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String corps(long produitId, int note) {
        return "{\"produitId\":" + produitId + ",\"note\":" + note + ",\"commentaire\":\"Très bien\"}";
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder requete, String corps) {
        return requete.contentType(MediaType.APPLICATION_JSON).content(corps);
    }

    private static JwtRequestPostProcessor client(String sub) {
        return role(sub, "CLIENT");
    }

    private static JwtRequestPostProcessor admin() {
        return role("admin-1", "ADMIN");
    }

    private static JwtRequestPostProcessor role(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub).claim("given_name", "Amira").claim("family_name", "Ben Salah"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
