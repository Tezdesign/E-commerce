package tn.esprit.commun.api;

import tn.esprit.commun.modele.ProduitIndexe;

import java.math.BigDecimal;
import java.util.List;

public record ProduitResume(Long produitId, String nom, BigDecimal prix, List<String> images, String categorieNom,
		Double noteMoyenne) {

	public static ProduitResume de(ProduitIndexe p) {
		return new ProduitResume(p.produitId(), p.nom(), p.prix(), p.images(), p.categorieNom(), p.noteMoyenne());
	}
}
