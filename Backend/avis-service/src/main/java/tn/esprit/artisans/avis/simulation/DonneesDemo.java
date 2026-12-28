package tn.esprit.artisans.avis.simulation;

import java.time.Instant;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.SignalementRequest;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.MotifSignalement;
import tn.esprit.artisans.avis.event.ProduitEvenement;
import tn.esprit.artisans.avis.repository.AvisRepository;
import tn.esprit.artisans.avis.repository.ProduitReferenceRepository;
import tn.esprit.artisans.avis.service.IAvisService;
import tn.esprit.artisans.avis.service.IProduitService;

/**
 * Données fictives pour la démonstration (app.demo.donnees=true), créées par les vrais services :
 * elles respectent les mêmes règles qu'un avis publié depuis le front.
 */
@Component
@ConditionalOnProperty(name = {"app.demo.donnees", "app.commandes.simulation"}, havingValue = "true")
public class DonneesDemo implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

    // Comptes de Backend/keycloak/tunicraft-realm.json
    private static final String CLIENT = "33333333-3333-4333-8333-333333333333";
    private static final String AMIRA = "44444444-4444-4444-8444-444444444444";
    private static final String ARTISAN = "22222222-2222-4222-8222-222222222222";
    private static final String AUTRE_ARTISAN = "demo-artisan-kairouan";

    private final CommandesSimulees commandes;
    private final IProduitService produitService;
    private final IAvisService avisService;
    private final AvisRepository avisRepository;
    private final ProduitReferenceRepository produitRepository;

    public DonneesDemo(CommandesSimulees commandes, IProduitService produitService, IAvisService avisService,
                       AvisRepository avisRepository, ProduitReferenceRepository produitRepository) {
        this.commandes = commandes;
        this.produitService = produitService;
        this.avisService = avisService;
        this.avisRepository = avisRepository;
        this.produitRepository = produitRepository;
    }

    @Override
    public void run(String... args) {
        // Les achats simulés sont en mémoire : à recréer à chaque démarrage.
        // Le client a reçu les produits 1, 2 et 5 (pas 3, 4 ni 6 : son avis y sera refusé).
        commandes.livrer(CLIENT, 1L);
        commandes.livrer(CLIENT, 2L);
        commandes.livrer(CLIENT, 5L);
        commandes.livrer(AMIRA, 1L);
        commandes.livrer(AMIRA, 3L);
        if (produitRepository.count() > 0) {
            return; // base déjà remplie (MySQL)
        }
        produit(1, "Assiette en céramique de Nabeul", ARTISAN);
        produit(2, "Vase peint à la main de Sejnane", ARTISAN);
        produit(3, "Tapis margoum de Kairouan", AUTRE_ARTISAN);
        produit(4, "Fouta en coton tissée", AUTRE_ARTISAN);
        produit(5, "Plateau en bois d'olivier", ARTISAN);
        produit(6, "Lanterne en cuivre martelé", AUTRE_ARTISAN);

        avis("demo-client-1", "Sonia K.", 1, 5, "Magnifique", "Couleurs superbes, très bien emballée.", 12);
        avis("demo-client-2", "Karim M.", 1, 4, "Belle finition", "Un peu plus petite que je ne pensais.", 9);
        avis("demo-client-3", "Ines T.", 1, 5, null, "Offerte à ma mère, elle l'adore !", 3);
        avis("demo-client-1", "Sonia K.", 2, 4, "Joli vase", "Pièce unique, on sent le travail à la main.", 7);
        avis("demo-client-2", "Karim M.", 3, 5, "Qualité remarquable", "Tissage serré, motifs traditionnels.", 20);
        avis("demo-client-3", "Ines T.", 3, 2, "Livraison lente", "Beau tapis, mais la couleur diffère.", 5);
        avis("demo-client-1", "Sonia K.", 4, 3, "Correct", "Douce, mais elle a déteint au premier lavage.", 2);
        Avis suspect = avis("demo-client-4", "Promo X.", 2, 1, "Nul",
                "N'achetez pas ici, visitez plutôt ma boutique en ligne !!!", 1);
        // Deux signalements : il en manque un pour que l'avis passe en modération
        for (String id : new String[] {"demo-client-1", "demo-client-2"}) {
            avisService.signaler(suspect.getId(), new SignalementRequest(MotifSignalement.PUBLICITE, null),
                    new Lecteur(id, id, false));
        }
        log.info("Données de démonstration créées");
    }

    private void produit(long id, String nom, String artisanId) {
        produitService.appliquer("produit.cree",
                new ProduitEvenement("demo-" + id, Instant.now(), id, nom, artisanId, "ACTIF"));
    }

    private Avis avis(String clientId, String nom, long produitId, int note, String titre, String texte, int jours) {
        commandes.livrer(clientId, produitId);
        Avis avis = avisService.publier(new AvisRequest(produitId, note, titre, texte),
                new Lecteur(clientId, nom, false));
        avis.setDateCreation(LocalDateTime.now().minusDays(jours));
        return avisRepository.save(avis);
    }
}
