package tn.esprit.catalogue.categorie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CategorieControllerTest {

	@Autowired
	MockMvc mvc;

	private ResultActions creer(String json) throws Exception {
		return mvc.perform(post("/categories").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	@Test
	void creationListeDoublonEtValidation() throws Exception {
		creer("{\"nom\":\"Poterie\"}").andExpect(status().isCreated());
		mvc.perform(get("/categories")).andExpect(status().isOk()).andExpect(jsonPath("$[0].nom").value("Poterie"));
		creer("{\"nom\":\"Poterie\"}").andExpect(status().isConflict());
		creer("{\"nom\":\"\"}").andExpect(status().isBadRequest());
	}

	@Test
	void lectureEstPubliqueEcritureDemandeLeRoleAdmin() throws Exception {
		String corps = "{\"nom\":\"Tapis\"}";
		mvc.perform(get("/categories")).andExpect(status().isOk()); // sans jeton
		mvc.perform(post("/categories").contentType(MediaType.APPLICATION_JSON).content(corps))
				.andExpect(status().isUnauthorized()); // sans jeton
		mvc.perform(post("/categories").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
				.contentType(MediaType.APPLICATION_JSON).content(corps)).andExpect(status().isForbidden()); // mauvais role
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
		mvc.perform(get("/actuator/loggers")).andExpect(status().isUnauthorized());
	}
}
