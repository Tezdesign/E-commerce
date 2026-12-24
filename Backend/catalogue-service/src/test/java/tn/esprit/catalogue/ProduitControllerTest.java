package tn.esprit.catalogue;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.catalogue.categorie.Categorie;
import tn.esprit.catalogue.categorie.CategorieRepository;
import tn.esprit.catalogue.messaging.CommandeAnnuleeListener;
import tn.esprit.catalogue.messaging.Evenements.CommandeAnnulee;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProduitControllerTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	CategorieRepository categories;

	@MockitoBean
	RabbitTemplate rabbit;

	@Autowired
	CommandeAnnuleeListener annulations;

	private void publie(String cle) {
		verify(rabbit).convertAndSend(eq("catalogue.events"), eq(cle), any(Object.class));
		clearInvocations(rabbit);
	}

	private static RequestPostProcessor avec(String sub, String role) {
		return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
	}

	@Test
	void creationReservationEtRetrait() throws Exception {
		Categorie cuir = new Categorie();
		cuir.setNom("Cuir");
		Long categorieId = categories.save(cuir).getId();
		String produit = "{\"nom\":\"Sac\",\"prix\":89.500,\"categorieId\":" + categorieId + ",\"quantiteInitiale\":5,\"seuilAlerte\":1}";

		mvc.perform(post("/produits").with(avec("c1", "CLIENT")).contentType(MediaType.APPLICATION_JSON).content(produit))
				.andExpect(status().isForbidden());
		String location = mvc.perform(post("/produits").with(avec("artisan-1", "ARTISAN"))
						.contentType(MediaType.APPLICATION_JSON).content(produit))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.artisanId").value("artisan-1"))
				.andReturn().getResponse().getHeader("Location");
		String url = java.net.URI.create(location).getPath();
		Long produitId = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
		publie("produit.cree");
		mvc.perform(delete("/categories/" + categorieId).with(avec("a", "ADMIN"))).andExpect(status().isConflict());

		mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.quantiteDisponible").value(5));

		// liste publique : filtre, pagination, bornes
		mvc.perform(get("/produits").param("categorieId", categorieId.toString())).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].quantiteDisponible").value(5))
				.andExpect(jsonPath("$.page.totalElements").value(1));
		mvc.perform(get("/produits").param("categorieId", "999999")).andExpect(jsonPath("$.page.totalElements").value(0));
		mvc.perform(get("/produits").param("size", "101")).andExpect(status().isBadRequest());

		reserver(url, avec("svc", "SERVICE_COMMANDES"), 3).andExpect(status().isOk()).andExpect(jsonPath("$.quantiteDisponible").value(2));
		reserver(url, avec("svc", "SERVICE_COMMANDES"), 3).andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("Stock insuffisant")).andExpect(jsonPath("$.details").isArray());
		verifyNoInteractions(rabbit); // 2 restants, seuil 1 : pas d'alerte, et aucun evenement pour l'echec
		reserver(url, avec("svc", "SERVICE_COMMANDES"), 2).andExpect(status().isOk());
		publie("stock.bas");

		// I-8 : annulation, le stock revient
		annulations.recevoir(new CommandeAnnulee("e1", 7L, List.of(new CommandeAnnulee.Ligne(produitId, 2))));
		mvc.perform(get(url)).andExpect(jsonPath("$.quantiteDisponible").value(2));
		assertThrows(AmqpRejectAndDontRequeueException.class, () -> annulations.recevoir(
				new CommandeAnnulee("e2", 8L, List.of(new CommandeAnnulee.Ligne(produitId, -1)))));

		reserver(url, avec("svc", "SERVICE_COMMANDES"), -5).andExpect(status().isBadRequest());
		reserver(url, avec("artisan-1", "ARTISAN"), 1).andExpect(status().isForbidden());

		String ajuster = "{\"operation\":\"AJUSTER\",\"quantite\":10}";
		mvc.perform(patch(url + "/stock").with(avec("artisan-2", "ARTISAN")).contentType(MediaType.APPLICATION_JSON).content(ajuster))
				.andExpect(status().isForbidden());
		mvc.perform(patch(url + "/stock").with(avec("artisan-1", "ARTISAN")).contentType(MediaType.APPLICATION_JSON).content(ajuster))
				.andExpect(status().isOk()).andExpect(jsonPath("$.quantiteDisponible").value(12));

		String modification = "{\"nom\":\"Sac neuf\",\"prix\":95,\"categorieId\":" + categorieId + ",\"statut\":\"ACTIF\"}";
		mvc.perform(put(url).with(avec("artisan-2", "ARTISAN")).contentType(MediaType.APPLICATION_JSON).content(modification))
				.andExpect(status().isForbidden());
		mvc.perform(put(url).with(avec("artisan-1", "ARTISAN")).contentType(MediaType.APPLICATION_JSON).content(modification))
				.andExpect(status().isOk()).andExpect(jsonPath("$.nom").value("Sac neuf"));
		publie("produit.modifie");

		mvc.perform(delete(url).with(avec("artisan-2", "ARTISAN"))).andExpect(status().isForbidden());
		mvc.perform(delete(url).with(avec("artisan-1", "ARTISAN"))).andExpect(status().isNoContent());
		publie("produit.supprime");
		mvc.perform(get(url)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Produit introuvable"));
		mvc.perform(get("/produits").param("categorieId", categorieId.toString()))
				.andExpect(jsonPath("$.page.totalElements").value(0));
	}

	private org.springframework.test.web.servlet.ResultActions reserver(String url, RequestPostProcessor qui, int quantite) throws Exception {
		return mvc.perform(patch(url + "/stock").with(qui).contentType(MediaType.APPLICATION_JSON)
				.content("{\"operation\":\"RESERVER\",\"quantite\":" + quantite + "}"));
	}
}
