package tn.esprit.commande;

import feign.FeignException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tn.esprit.commande.client.CatalogueClient;
import tn.esprit.commande.client.ProduitDto;

import java.math.BigDecimal;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CommandeControllerTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	CatalogueClient catalogue;

	private ResultActions commander(int quantite) throws Exception {
		return mvc.perform(post("/commandes").with(jwt()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"produitId\":1,\"quantite\":" + quantite + "}"));
	}

	private static FeignException erreurDistante(int statut) {
		Request requete = Request.create(Request.HttpMethod.GET, "http://catalogue-service", Map.of(), null, null, null);
		return FeignException.errorStatus("test", Response.builder().status(statut).request(requete).headers(Map.of()).build());
	}

	@Test
	void reglesEtErreursDistantes() throws Exception {
		when(catalogue.produit(1L)).thenReturn(new ProduitDto(1L, "Sac", new BigDecimal("89.500"), "ACTIF", 5));
		commander(2).andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(179.0));
		commander(0).andExpect(status().isBadRequest());
		mvc.perform(post("/commandes").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnauthorized()); // sans jeton : 401, pas une redirection

		doThrow(erreurDistante(409)).when(catalogue).modifierStock(any(), any());
		commander(2).andExpect(status().isConflict());

		doThrow(erreurDistante(404)).when(catalogue).produit(1L);
		commander(2).andExpect(status().isNotFound());

		doThrow(erreurDistante(503)).when(catalogue).produit(1L);
		commander(2).andExpect(status().isServiceUnavailable());
	}
}
