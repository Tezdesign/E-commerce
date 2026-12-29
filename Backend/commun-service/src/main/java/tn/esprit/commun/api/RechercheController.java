package tn.esprit.commun.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.bson.types.Decimal128;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.commun.modele.ProduitIndexe;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.regex.Pattern;

@RestController
@Tag(name = "Recherche")
public class RechercheController {

	private final MongoTemplate mongo;

	RechercheController(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	@Operation(summary = "Chercher des produits actifs par texte, catégorie et prix")
	@GetMapping("/recherche/produits")
	public PagedModel<ProduitResume> chercher(@RequestParam(required = false) @Size(max = 100) String q,
			@RequestParam(required = false) Long categorieId,
			@RequestParam(required = false) BigDecimal prixMin,
			@RequestParam(required = false) BigDecimal prixMax,
			@RequestParam(defaultValue = "0") @PositiveOrZero int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		if (prixMin != null && prixMax != null && prixMin.compareTo(prixMax) > 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "prixMin dépasse prixMax");
		}
		Query requete = new Query().with(Sort.by(Sort.Direction.DESC, "dernierEvenementAt"));
		requete.addCriteria(Criteria.where("statut").is("ACTIF"));
		if (q != null && !q.isBlank()) {
			// chaque mot tapé doit se trouver dans le nom ou la description, même incomplet
			requete.addCriteria(new Criteria().andOperator(Arrays.stream(q.strip().split("\\s+")).map(mot -> {
				Pattern motif = motif(mot);
				return new Criteria().orOperator(Criteria.where("nom").regex(motif), Criteria.where("description").regex(motif));
			}).toList()));
		}
		if (categorieId != null) {
			requete.addCriteria(Criteria.where("categorieId").is(categorieId));
		}
		if (prixMin != null || prixMax != null) {
			Criteria prix = Criteria.where("prix");
			if (prixMin != null) {
				prix.gte(new Decimal128(prixMin));
			}
			if (prixMax != null) {
				prix.lte(new Decimal128(prixMax));
			}
			requete.addCriteria(prix);
		}
		long total = mongo.count(Query.of(requete).limit(-1).skip(-1), ProduitIndexe.class);
		var pagination = PageRequest.of(page, size);
		var produits = mongo.find(requete.skip(pagination.getOffset()).limit(size), ProduitIndexe.class)
				.stream().map(ProduitResume::de).toList();
		return new PagedModel<>(new PageImpl<>(produits, pagination, total));
	}

	// ponytail: expression régulière, donc tous les produits sont parcourus ; un moteur de recherche si le catalogue grossit
	private static Pattern motif(String mot) {
		StringBuilder r = new StringBuilder();
		String sansAccents = Normalizer.normalize(mot, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
		for (char c : sansAccents.toCharArray()) {
			r.append(switch (c) {
				case 'a' -> "[aàâä]";
				case 'c' -> "[cç]";
				case 'e' -> "[eéèêë]";
				case 'i' -> "[iîï]";
				case 'o' -> "[oôö]";
				case 'u' -> "[uùûü]";
				default -> Character.isLetterOrDigit(c) ? String.valueOf(c) : "\\" + c;
			});
		}
		return Pattern.compile(r.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
	}
}
