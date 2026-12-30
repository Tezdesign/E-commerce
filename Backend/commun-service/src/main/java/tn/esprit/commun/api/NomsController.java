package tn.esprit.commun.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.commun.modele.NomClient;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.modele.Vente;

import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/** Des noms lisibles pour les pages de paiement, à la place des identifiants. */
@RestController
@Tag(name = "Noms")
public class NomsController {

	record Noms(Map<String, String> clients, Map<Long, String> commandes) {
	}

	private final MongoTemplate mongo;

	NomsController(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	static void retenir(MongoTemplate mongo, Authentication appelant) {
		if (appelant.getPrincipal() instanceof Jwt jeton
				&& appelant.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CLIENT"))) {
			String prenom = jeton.getClaimAsString("given_name");
			String famille = jeton.getClaimAsString("family_name");
			String nom = ((prenom == null ? "" : prenom) + " " + (famille == null ? "" : famille)).trim();
			if (!nom.isEmpty()) {
				mongo.save(new NomClient(appelant.getName(), nom));
			}
		}
	}

	@Operation(summary = "Noms des clients et des commandes : tout pour l'admin, les siens pour un client")
	@SecurityRequirement(name = "bearer")
	@GetMapping("/noms")
	public Noms noms(Authentication appelant) {
		retenir(mongo, appelant);
		boolean admin = appelant.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
		Query ventes = admin ? new Query() : query(where("clientId").is(appelant.getName()));
		Query clients = admin ? new Query() : query(where("_id").is(appelant.getName()));
		Map<Long, String> produits = mongo.findAll(ProduitIndexe.class).stream()
				.collect(Collectors.toMap(ProduitIndexe::produitId, ProduitIndexe::nom));
		return new Noms(
				mongo.find(clients, NomClient.class).stream().collect(Collectors.toMap(NomClient::id, NomClient::nom)),
				mongo.find(ventes, Vente.class).stream()
						.filter(v -> v.lignes() != null && !v.lignes().isEmpty()
								&& produits.containsKey(v.lignes().get(0).produitId()))
						.collect(Collectors.toMap(Vente::commandeId, v -> produits.get(v.lignes().get(0).produitId())
								+ (v.lignes().size() > 1 ? " + " + (v.lignes().size() - 1) : ""))));
	}
}
