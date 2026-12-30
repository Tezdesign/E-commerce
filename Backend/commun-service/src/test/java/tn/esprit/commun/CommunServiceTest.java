package tn.esprit.commun;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitOperations.OperationsCallback;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.commun.messaging.Ecouteurs;
import tn.esprit.commun.messaging.Ecouteurs.*;
import tn.esprit.commun.messaging.EnvoiSuggestions;
import tn.esprit.commun.modele.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CommunServiceTest {

	@Autowired MockMvc mvc;
	@Autowired MongoTemplate mongo;
	@Autowired Ecouteurs ecouteurs;
	@Autowired EnvoiSuggestions suggestions;
	@MockitoBean RabbitTemplate rabbit;

	private final Instant maintenant = Instant.now();

	@BeforeEach
	void donnees() {
		for (Class<?> c : List.of(ProduitIndexe.class, Consultation.class, Vente.class, Suggestion.class, NomClient.class)) {
			mongo.remove(new Query(), c);
		}
		when(rabbit.invoke(any())).thenAnswer(a -> a.<OperationsCallback<?>>getArgument(0).doInRabbit(rabbit));
		produit(1, "Sac en cuir", "80.000", 1, "a1");
		produit(2, "Ceinture en cuir", "30.000", 1, "a1");
		produit(3, "Tapis de Kairouan", "250.000", 2, "a2");
		produit(4, "Babouches", "40.000", 1, "a2");
	}

	private void produit(long id, String nom, String prix, long categorie, String artisan) {
		ecouteurs.produit(new Produit(maintenant, id, nom, "fait main", new BigDecimal(prix), categorie,
				"cat" + categorie, artisan, "ACTIF", List.of()), "produit.cree");
	}

	private void payee(long commande, String client, long... produits) {
		ecouteurs.commande(new Commande(maintenant, commande, client, java.util.Arrays.stream(produits)
				.mapToObj(p -> new Vente.Ligne(p, 2, new BigDecimal("10.500"))).toList()), "commande.payee");
	}

	private static RequestPostProcessor avec(String sub, String role) {
		return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
	}

	@Test
	void rechercheParTexteEtPrix() throws Exception {
		mvc.perform(get("/recherche/produits").param("q", "cuir").param("prixMax", "50"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].produitId").value(2));
		// mot incomplet et accent en trop trouvent quand même ; un caractère spécial ne casse rien
		mvc.perform(get("/recherche/produits").param("q", "CUÎ").param("prixMax", "50"))
				.andExpect(jsonPath("$.content[0].produitId").value(2));
		mvc.perform(get("/recherche/produits").param("q", "cuir("))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(0));
		mvc.perform(get("/recherche/produits").param("size", "3"))
				.andExpect(jsonPath("$.page.totalElements").value(4))
				.andExpect(jsonPath("$.content.length()").value(3));
		mvc.perform(get("/recherche/produits").param("prixMin", "9").param("prixMax", "1"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("prixMin dépasse prixMax"));
	}

	@Test
	void evenementsEnDoubleOuEnDesordre() throws Exception {
		ecouteurs.produit(new Produit(maintenant, 1L, null, null, null, null, null, null, null, null), "produit.supprime");
		// un ancien ProduitModifie ne fait pas reapparaitre le produit
		ecouteurs.produit(new Produit(maintenant.minusSeconds(60), 1L, "Ancien", "", BigDecimal.ONE, 1L, "cat1", "a1",
				"ACTIF", List.of()), "produit.modifie");
		mvc.perform(get("/recommandations/produits/1")).andExpect(status().isNotFound());
		// un avis recu avant le produit est conserve
		ecouteurs.avis(new Avis(maintenant, 9L, 4.5, 2));
		produit(9, "Couffin", "20.000", 3, "a1");
		mvc.perform(get("/recherche/produits").param("q", "couffin"))
				.andExpect(jsonPath("$.content[0].noteMoyenne").value(4.5));
	}

	@Test
	void recommandations() throws Exception {
		payee(100, "autre", 1, 3);
		// achete avec le sac : le tapis passe devant, puis la meme categorie
		mvc.perform(get("/recommandations/produits/1"))
				.andExpect(jsonPath("$[0].produitId").value(3))
				.andExpect(jsonPath("$[1].produitId").value(2))
				.andExpect(jsonPath("$.length()").value(3));
		// deja achete : exclu ; categorie consultee : en tete
		payee(101, "c1", 2);
		mvc.perform(post("/consultations").with(avec("c1", "CLIENT")).contentType("application/json")
				.content("{\"produitId\":4}")).andExpect(status().isCreated());
		mvc.perform(get("/recommandations/moi").with(avec("c1", "CLIENT")))
				.andExpect(jsonPath("$[0].produitId").value(4))
				.andExpect(jsonPath("$[?(@.produitId == 2)]").isEmpty());
	}

	@Test
	void tableauDeBordDeLArtisan() throws Exception {
		payee(200, "c1", 1, 3);
		ecouteurs.paiement(new Paiement(200L, new BigDecimal("42.000")));
		ecouteurs.livraison(new Livraison(maintenant.plus(Duration.ofHours(48)), 200L));
		payee(201, "c2", 1);
		ecouteurs.commande(new Commande(null, 201L, null, null), "commande.annulee");
		ecouteurs.avis(new Avis(maintenant, 1L, 4.0, 3));
		mvc.perform(get("/tableau-de-bord/artisan").with(avec("a1", "ARTISAN")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombreVentes").value(1))
				.andExpect(jsonPath("$.chiffreAffaires").value(21.0))
				.andExpect(jsonPath("$.montantEncaisse").value(21.0))
				.andExpect(jsonPath("$.delaiMoyenLivraisonHeures").value(48.0))
				.andExpect(jsonPath("$.noteMoyenne").value(4.0));
	}

	@Test
	void suggestionUneFoisParSemaine() throws Exception {
		mvc.perform(post("/consultations").with(avec("c1", "CLIENT")).contentType("application/json")
				.content("{\"produitId\":1}")).andExpect(status().isCreated());
		suggestions.envoyer();
		suggestions.envoyer();
		verify(rabbit, times(1)).convertAndSend(eq("commun.events"), eq("suggestion.prete"), any(Object.class));
	}

	@Test
	void acces() throws Exception {
		mvc.perform(get("/recommandations/moi")).andExpect(status().isUnauthorized());
		mvc.perform(get("/tableau-de-bord/artisan").with(avec("c1", "CLIENT"))).andExpect(status().isForbidden());
		mvc.perform(post("/consultations").with(avec("c1", "CLIENT")).contentType("application/json")
				.content("{\"produitId\":999}")).andExpect(status().isNotFound());
	}

	@Test
	void nomsAuLieuDesIdentifiants() throws Exception {
		payee(7, "c1", 1, 2);
		payee(8, "c2", 3);
		var client = jwt().jwt(j -> j.subject("c1").claim("given_name", "Amira").claim("family_name", "Ben Salah"))
				.authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
		// un client ne reçoit que ses commandes et son nom
		mvc.perform(get("/noms").with(client)).andExpect(status().isOk())
				.andExpect(jsonPath("$.commandes.7").value("Sac en cuir + 1"))
				.andExpect(jsonPath("$.commandes.8").doesNotExist());
		mvc.perform(get("/noms").with(avec("adm", "ADMIN"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.clients.c1").value("Amira Ben Salah"))
				.andExpect(jsonPath("$.commandes.8").value("Tapis de Kairouan"));
		mvc.perform(get("/noms")).andExpect(status().isUnauthorized());
	}
}
