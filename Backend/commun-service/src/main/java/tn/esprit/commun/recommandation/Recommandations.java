package tn.esprit.commun.recommandation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.commun.modele.Consultation;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.modele.Vente;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

// Score hybride de 0 a 1 : achetes ensemble, categorie, popularite, note.
// ponytail: tout est calcule en memoire a chaque appel, suffisant jusqu'a quelques milliers de produits ;
// au-dela, agregations MongoDB ou scores precalcules
@Service
public class Recommandations {

	private final MongoTemplate mongo;
	private final double[] poidsSimilaires;
	private final double[] poidsPersonnel;

	Recommandations(MongoTemplate mongo,
			@Value("${commun.score.similaires}") double[] poidsSimilaires,
			@Value("${commun.score.personnel}") double[] poidsPersonnel) {
		this.mongo = mongo;
		this.poidsSimilaires = poidsSimilaires;
		this.poidsPersonnel = poidsPersonnel;
	}

	public List<ProduitIndexe> similaires(ProduitIndexe produit) {
		Set<Long> origine = Set.of(produit.produitId());
		return classer(poidsSimilaires, origine, achetesAvec(origine),
				p -> Objects.equals(p.categorieId(), produit.categorieId()) ? 1.0 : 0.0);
	}

	public List<ProduitIndexe> pour(String clientId) {
		Set<Long> achetes = mongo.find(query(where("clientId").is(clientId).and("annulee").ne(true)), Vente.class)
				.stream().flatMap(v -> lignes(v).stream()).map(Vente.Ligne::produitId).collect(Collectors.toSet());

		// affinite : part de chaque categorie dans les consultations recentes et les achats du client
		List<Long> vus = new ArrayList<>(mongo.find(query(where("clientId").is(clientId)
						.and("consulteLe").gte(depuis(30))), Consultation.class)
				.stream().map(Consultation::categorieId).toList());
		mongo.find(query(where("_id").in(achetes)), ProduitIndexe.class).forEach(p -> vus.add(p.categorieId()));
		Map<Long, Long> parCategorie = vus.stream().filter(Objects::nonNull)
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

		return classer(poidsPersonnel, achetes, achetesAvec(achetes),
				p -> parCategorie.getOrDefault(p.categorieId(), 0L).doubleValue());
	}

	// nombre de commandes payees qui contiennent a la fois le produit et l'un de ceux de depart
	private Map<Long, Long> achetesAvec(Set<Long> produitIds) {
		if (produitIds.isEmpty()) {
			return Map.of();
		}
		return mongo.find(query(where("lignes.produitId").in(produitIds).and("annulee").ne(true)
						.and("payeeLe").ne(null)), Vente.class).stream()
				.flatMap(v -> lignes(v).stream().map(Vente.Ligne::produitId).distinct())
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
	}

	private List<ProduitIndexe> classer(double[] poids, Set<Long> exclus, Map<Long, Long> ensemble,
			Function<ProduitIndexe, Double> categorie) {
		List<ProduitIndexe> candidats = mongo.find(query(where("statut").is("ACTIF").and("_id").nin(exclus)),
				ProduitIndexe.class);
		Map<Long, Long> popularite = mongo.find(query(where("consulteLe").gte(depuis(30))), Consultation.class)
				.stream().collect(Collectors.groupingBy(Consultation::produitId, Collectors.counting()));

		List<Function<ProduitIndexe, Double>> signaux = List.of(
				p -> ensemble.getOrDefault(p.produitId(), 0L).doubleValue(),
				categorie,
				p -> popularite.getOrDefault(p.produitId(), 0L).doubleValue());
		double[] maximums = signaux.stream()
				.mapToDouble(s -> candidats.stream().mapToDouble(s::apply).max().orElse(0)).toArray();

		Map<Long, Double> scores = candidats.stream().collect(Collectors.toMap(ProduitIndexe::produitId, p -> {
			double score = poids[3] * (p.noteMoyenne() == null ? 0 : p.noteMoyenne() / 5);
			for (int i = 0; i < 3; i++) {
				score += maximums[i] == 0 ? 0 : poids[i] * signaux.get(i).apply(p) / maximums[i];
			}
			return score;
		}));
		return candidats.stream()
				.sorted(Comparator.<ProduitIndexe>comparingDouble(p -> scores.get(p.produitId())).reversed()
						.thenComparing(ProduitIndexe::produitId))
				.limit(10).toList();
	}

	private static List<Vente.Ligne> lignes(Vente v) {
		return v.lignes() == null ? List.of() : v.lignes();
	}

	private static Instant depuis(int jours) {
		return Instant.now().minus(Duration.ofDays(jours));
	}
}
