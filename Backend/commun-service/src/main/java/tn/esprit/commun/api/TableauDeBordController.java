package tn.esprit.commun.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.modele.Vente;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@RestController
@Tag(name = "Tableau de bord")
public class TableauDeBordController {

	private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

	record VenteProduit(Long produitId, String nom, int quantite, BigDecimal montant) {
	}

	record Tableau(LocalDate du, LocalDate au, BigDecimal chiffreAffaires, BigDecimal montantEncaisse,
			int nombreVentes, List<VenteProduit> meilleursProduits, Double delaiMoyenLivraisonHeures,
			Double noteMoyenne) {
	}

	private final MongoTemplate mongo;

	TableauDeBordController(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	@Operation(summary = "Ventes de l'artisan connecté, sur les 30 derniers jours par défaut")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ARTISAN')")
	@GetMapping("/tableau-de-bord/artisan")
	public Tableau artisan(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
			Authentication appelant) {
		LocalDate fin = au != null ? au : LocalDate.now(TUNIS);
		LocalDate debut = du != null ? du : fin.minusDays(30);
		if (debut.isAfter(fin)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "du est après au");
		}
		Map<Long, ProduitIndexe> produits = mongo
				.find(query(where("artisanId").is(appelant.getName())), ProduitIndexe.class)
				.stream().collect(Collectors.toMap(ProduitIndexe::produitId, p -> p));
		List<Vente> ventes = mongo.find(query(where("lignes.produitId").in(produits.keySet())
				.and("annulee").ne(true)
				.and("payeeLe").gte(debut.atStartOfDay(TUNIS).toInstant())
				.lt(fin.plusDays(1).atStartOfDay(TUNIS).toInstant())), Vente.class);

		BigDecimal total = BigDecimal.ZERO;
		BigDecimal encaisse = BigDecimal.ZERO;
		Map<Long, VenteProduit> parProduit = new HashMap<>();
		for (Vente vente : ventes) {
			// une commande peut contenir des produits d'autres artisans : on ne compte que les siens
			for (Vente.Ligne l : vente.lignes()) {
				if (!produits.containsKey(l.produitId())) {
					continue;
				}
				BigDecimal montant = l.prixUnitaire().multiply(BigDecimal.valueOf(l.quantite()));
				total = total.add(montant);
				if (vente.montantConfirme() != null) {
					encaisse = encaisse.add(montant);
				}
				parProduit.merge(l.produitId(),
						new VenteProduit(l.produitId(), produits.get(l.produitId()).nom(), l.quantite(), montant),
						(a, b) -> new VenteProduit(a.produitId(), a.nom(), a.quantite() + b.quantite(), a.montant().add(b.montant())));
			}
		}
		List<VenteProduit> meilleurs = parProduit.values().stream()
				.sorted(Comparator.comparingInt(VenteProduit::quantite).reversed()).limit(5).toList();

		var delai = ventes.stream().filter(v -> v.livreeLe() != null)
				.mapToDouble(v -> Duration.between(v.payeeLe(), v.livreeLe()).toMinutes() / 60.0).average();
		// moyenne ponderee par le nombre d'avis de chaque produit
		List<ProduitIndexe> notes = produits.values().stream()
				.filter(p -> p.noteMoyenne() != null && p.nombreAvis() != null && p.nombreAvis() > 0).toList();
		int avis = notes.stream().mapToInt(ProduitIndexe::nombreAvis).sum();
		Double note = avis == 0 ? null
				: notes.stream().mapToDouble(p -> p.noteMoyenne() * p.nombreAvis()).sum() / avis;

		return new Tableau(debut, fin, total, encaisse, ventes.size(), meilleurs,
				delai.isPresent() ? delai.getAsDouble() : null, note);
	}
}
