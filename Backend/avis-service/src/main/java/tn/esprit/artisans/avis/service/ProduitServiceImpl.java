package tn.esprit.artisans.avis.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.avis.entity.ProduitReference;
import tn.esprit.artisans.avis.event.ProduitEvenement;
import tn.esprit.artisans.avis.exception.EvenementInvalideException;
import tn.esprit.artisans.avis.repository.ProduitReferenceRepository;

@Service
public class ProduitServiceImpl implements IProduitService {

    private static final Logger log = LoggerFactory.getLogger(ProduitServiceImpl.class);
    private static final String SUPPRIME = "produit.supprime";

    private final ProduitReferenceRepository repository;

    public ProduitServiceImpl(ProduitReferenceRepository repository) {
        this.repository = repository;
    }

    /**
     * Idempotent : recevoir deux fois le même événement donne le même résultat.
     * Les avis d'un produit retiré ne sont pas effacés, seulement cachés : ils reviennent si le produit revient.
     */
    @Override
    @Transactional
    public void appliquer(String cle, ProduitEvenement e) {
        if (e.produitId() == null || e.occurredAt() == null) {
            throw new EvenementInvalideException("produitId ou occurredAt manquant (" + cle + ")");
        }
        ProduitReference produit = repository.findById(e.produitId())
                .orElseGet(() -> new ProduitReference(e.produitId()));
        if (produit.getDernierEvenementAt() != null && produit.getDernierEvenementAt().isAfter(e.occurredAt())) {
            log.info("Événement {} du produit {} ignoré : plus ancien que le dernier traité", cle, e.produitId());
            return;
        }
        if (SUPPRIME.equals(cle)) {
            produit.setActif(false);
        } else {
            produit.setNom(e.nom());
            produit.setArtisanId(e.artisanId());
            produit.setActif(e.statut() == null || "ACTIF".equals(e.statut()));
        }
        produit.setDernierEvenementAt(e.occurredAt());
        repository.save(produit);
        log.info("Produit {} mis à jour ({}, actif={})", e.produitId(), cle, produit.isActif());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean estRetire(Long produitId) {
        return repository.findById(produitId).map(p -> !p.isActif()).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> noms(Collection<Long> produitIds) {
        Map<Long, String> noms = new HashMap<>();
        repository.findAllById(produitIds).forEach(p -> noms.put(p.getProduitId(), p.getNom()));
        return noms;
    }
}
