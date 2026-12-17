package tn.esprit.catalogue.categorie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import tn.esprit.catalogue.messaging.CatalogueProducer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CategorieControllerTest {

	@Autowired
	MockMvc mvc;

	// pas de RabbitMQ pendant les tests
	@MockitoBean
	CatalogueProducer producer;

	private ResultActions creer(String json) throws Exception {
		return mvc.perform(post("/categories").contentType(MediaType.APPLICATION_JSON).content(json));
	}

	@Test
	void creationListeDoublonEtValidation() throws Exception {
		creer("{\"nom\":\"Poterie\"}").andExpect(status().isCreated());
		verify(producer).envoyerNotification("Nouvelle catégorie disponible : Poterie");
		mvc.perform(get("/categories")).andExpect(status().isOk()).andExpect(jsonPath("$[0].nom").value("Poterie"));
		creer("{\"nom\":\"Poterie\"}").andExpect(status().isConflict());
		creer("{\"nom\":\"\"}").andExpect(status().isBadRequest());
		verifyNoMoreInteractions(producer); // ni doublon ni donnees invalides ne publient
	}
}
