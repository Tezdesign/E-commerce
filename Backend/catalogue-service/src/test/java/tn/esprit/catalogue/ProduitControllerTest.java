package tn.esprit.catalogue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitOperations.OperationsCallback;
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
import tn.esprit.catalogue.messaging.PublicationEvenements;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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

	@Autowired
	PublicationEvenements publication;

	private void publie(String cle) {
		publication.envoyer();
		verify(rabbit).send(eq("catalogue.events"), eq(cle), any(Message.class));
		clearInvocations(rabbit);
	}

	@BeforeEach
	void brokerDisponible() {
		when(rabbit.invoke(any())).thenAnswer(appel -> appel.<OperationsCallback<?>>getArgument(0).doInRabbit(rabbit));
	}

	// broker en panne : l'evenement est garde, puis envoye au retour
	private void brokerEnPannePuisDeRetour() {
		doThrow(new AmqpConnectException(new java.net.ConnectException())).when(rabbit)
				.send(anyString(), anyString(), any(Message.class));
		publication.envoyer();
		reset(rabbit);
		brokerDisponible();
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
		brokerEnPannePuisDeRetour();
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
		publication.envoyer();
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
		// il retire son propre produit : aucune alerte pour lui
		publication.envoyer();
		verify(rabbit, never()).send(eq("catalogue.events"), eq("retrait.produit"), any(Message.class));
		verify(rabbit).send(eq("catalogue.events"), eq("produit.supprime"), any(Message.class));
		clearInvocations(rabbit);
		mvc.perform(get(url)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Produit introuvable"));
		mvc.perform(get("/produits").param("categorieId", categorieId.toString()))
				.andExpect(jsonPath("$.page.totalElements").value(0));

		// l'artisan voit encore son produit masque ; les autres non
		mvc.perform(get("/produits/mes-produits").with(avec("artisan-1", "ARTISAN"))).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].statut").value("MASQUE")).andExpect(jsonPath("$[0].quantiteDisponible").value(12))
				.andExpect(jsonPath("$[0].seuilAlerte").value(1));
		mvc.perform(get("/produits/mes-produits").with(avec("artisan-2", "ARTISAN"))).andExpect(jsonPath("$").isEmpty());
		mvc.perform(get("/produits/mes-produits").with(avec("c1", "CLIENT"))).andExpect(status().isForbidden());
		mvc.perform(get("/produits/mes-produits")).andExpect(status().is4xxClientError());

		// retire par l'admin : l'artisan est prevenu
		mvc.perform(put(url).with(avec("artisan-1", "ARTISAN")).contentType(MediaType.APPLICATION_JSON).content(modification))
				.andExpect(status().isOk());
		publie("produit.modifie");
		mvc.perform(delete(url).with(avec("a", "ADMIN"))).andExpect(status().isNoContent());
		publication.envoyer();
		verify(rabbit).send(eq("catalogue.events"), eq("produit.supprime"), any(Message.class));
		verify(rabbit).send(eq("catalogue.events"), eq("retrait.produit"), any(Message.class));
	}

	@Test
	void categorieRenommeeEtRepublication() throws Exception {
		Categorie bois = new Categorie();
		bois.setNom("Bois");
		Long id = categories.save(bois).getId();
		mvc.perform(post("/produits").with(avec("artisan-1", "ARTISAN")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"nom\":\"Bol\",\"prix\":12,\"categorieId\":" + id + ",\"quantiteInitiale\":1,\"seuilAlerte\":0}"))
				.andExpect(status().isCreated());
		publication.envoyer();
		clearInvocations(rabbit);

		// seule la description change : rien a publier
		renommer(id, "Bois", "olivier");
		publication.envoyer();
		verifyNoInteractions(rabbit);
		renommer(id, "Bois d'olivier", "olivier");
		publie("produit.modifie");

		mvc.perform(post("/produits/republication").with(avec("artisan-1", "ARTISAN"))).andExpect(status().isForbidden());
		mvc.perform(post("/produits/republication").with(avec("a", "ADMIN"))).andExpect(status().isAccepted())
				.andExpect(jsonPath("$.produits").isNumber());
		publication.envoyer();
		verify(rabbit, atLeastOnce()).send(eq("catalogue.events"), eq("produit.modifie"), any(Message.class));
	}

	private void renommer(Long id, String nom, String description) throws Exception {
		mvc.perform(put("/categories/" + id).with(avec("a", "ADMIN")).contentType(MediaType.APPLICATION_JSON)
				.content("{\"nom\":\"" + nom + "\",\"description\":\"" + description + "\"}"))
				.andExpect(status().isOk());
	}

	private org.springframework.test.web.servlet.ResultActions reserver(String url, RequestPostProcessor qui, int quantite) throws Exception {
		return mvc.perform(patch(url + "/stock").with(qui).contentType(MediaType.APPLICATION_JSON)
				.content("{\"operation\":\"RESERVER\",\"quantite\":" + quantite + "}"));
	}
}
