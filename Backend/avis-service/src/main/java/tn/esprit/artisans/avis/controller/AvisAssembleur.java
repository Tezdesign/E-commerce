package tn.esprit.artisans.avis.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.dto.AvisResponse;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.PageResponse;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.repository.SignalementRepository;
import tn.esprit.artisans.avis.service.IProduitService;

/** Complète les avis avec le nom du produit et le nombre de signalements : une requête par page, pas par avis. */
@Component
public class AvisAssembleur {

    private final IProduitService produitService;
    private final SignalementRepository signalementRepository;

    public AvisAssembleur(IProduitService produitService, SignalementRepository signalementRepository) {
        this.produitService = produitService;
        this.signalementRepository = signalementRepository;
    }

    public AvisResponse un(Avis avis, Lecteur lecteur) {
        return page(new PageImpl<>(List.of(avis)), lecteur).content().get(0);
    }

    public PageResponse<AvisResponse> page(Page<Avis> avis, Lecteur lecteur) {
        Set<Long> produits = avis.stream().map(Avis::getProduitId).collect(Collectors.toSet());
        Map<Long, String> noms = produitService.noms(produits);
        Map<Long, Long> signalements = lecteur.admin() && avis.hasContent()
                ? signalementRepository.compterOuverts(avis.map(Avis::getId).getContent()).stream()
                        .collect(Collectors.toMap(SignalementRepository.Compte::getAvisId,
                                SignalementRepository.Compte::getNombre))
                : Map.of();
        return PageResponse.from(avis, a -> AvisResponse.from(a, noms.get(a.getProduitId()), lecteur,
                signalements.getOrDefault(a.getId(), 0L)));
    }
}
