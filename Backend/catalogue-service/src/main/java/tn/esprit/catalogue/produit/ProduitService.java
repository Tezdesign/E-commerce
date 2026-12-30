package tn.esprit.catalogue.produit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.catalogue.categorie.Categorie;
import tn.esprit.catalogue.categorie.CategorieRepository;
import tn.esprit.catalogue.messaging.Evenements;
import tn.esprit.catalogue.messaging.Evenements.*;
import tn.esprit.catalogue.produit.ProduitDtos.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProduitService {

	private final ProduitRepository produits;
	private final StockRepository stocks;
	private final CategorieRepository categories;

	private static final Logger log = LoggerFactory.getLogger(ProduitService.class);

	private final ApplicationEventPublisher evenements;

	public ProduitService(ProduitRepository produits, StockRepository stocks, CategorieRepository categories,
			ApplicationEventPublisher evenements) {
		this.evenements = evenements;
		this.produits = produits;
		this.stocks = stocks;
		this.categories = categories;
	}

	public ProduitReponse creer(NouveauProduit demande, String artisanId) {
		Categorie categorie = categorie(demande.categorieId());
		Produit nouveau = new Produit(demande.nom(), demande.description(), demande.prix(),
				demande.images(), categorie, artisanId);
		nouveau.situer(demande.adresseAtelier());
		Produit produit = produits.save(nouveau);
		stocks.save(new Stock(produit.getId(), demande.quantiteInitiale(), demande.seuilAlerte()));
		annoncer(produit, true);
		return reponse(produit, demande.quantiteInitiale());
	}

	// produits ACTIF seulement, les plus recents d'abord
	@Transactional(readOnly = true)
	public Page<ProduitReponse> lister(Long categorieId, int page, int size) {
		PageRequest demande = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
		Page<Produit> trouves = categorieId == null
				? produits.findByStatut(Produit.Statut.ACTIF, demande)
				: produits.findByStatutAndCategorieId(Produit.Statut.ACTIF, categorieId, demande);
		Map<Long, Integer> quantites = stocks.findByProduitIdIn(trouves.map(Produit::getId).getContent()).stream()
				.collect(Collectors.toMap(Stock::getProduitId, Stock::getQuantiteDisponible));
		return trouves.map(p -> reponse(p, quantites.getOrDefault(p.getId(), 0)));
	}

	// tous les produits de l'artisan, masques compris
	// ponytail: pas de pagination, a ajouter si un artisan depasse quelques centaines de produits
	@Transactional(readOnly = true)
	public List<ProduitReponse> mesProduits(String artisanId) {
		List<Produit> trouves = produits.findByArtisanIdOrderByIdDesc(artisanId);
		Map<Long, Stock> parProduit = stocks.findByProduitIdIn(trouves.stream().map(Produit::getId).toList()).stream()
				.collect(Collectors.toMap(Stock::getProduitId, stock -> stock));
		return trouves.stream().map(p -> {
			Stock stock = parProduit.get(p.getId());
			return stock == null ? reponse(p, 0) : reponse(p, stock.getQuantiteDisponible(), stock.getSeuilAlerte());
		}).toList();
	}

	@Transactional(readOnly = true)
	public ProduitReponse detail(Long id) {
		Produit produit = actif(id);
		return reponse(produit, stocks.findByProduitId(id).map(Stock::getQuantiteDisponible).orElse(0));
	}

	public ProduitReponse modifier(Long id, ModificationProduit demande, Authentication appelant) {
		// un produit masque reste modifiable par son artisan (pour le reactiver)
		Produit produit = produits.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable"));
		exigerProprietaire(produit, appelant);
		produit.modifier(demande.nom(), demande.description(), demande.prix(), demande.images(),
				categorie(demande.categorieId()), demande.statut());
		produit.situer(demande.adresseAtelier());
		annoncer(produit, false);
		return reponse(produit, stocks.findByProduitId(id).map(Stock::getQuantiteDisponible).orElse(0));
	}

	// I-7 : le nom de la categorie voyage dans l'evenement de chacun de ses produits
	public void annoncerCategorie(Long categorieId) {
		produits.findByCategorieId(categorieId).forEach(p -> annoncer(p, false));
	}

	// I-7 : renvoie tout, masques compris, pour remplir ou reconstruire l'index du service intelligence
	// ponytail: tout en une transaction, a decouper par pages au-dela de quelques milliers de produits
	public int republier() {
		List<Produit> tous = produits.findAll();
		tous.forEach(p -> annoncer(p, false));
		return tous.size();
	}

	// I-8 : le stock revient meme si le produit a ete masque entre-temps
	public void libererStock(CommandeAnnulee commande) {
		for (CommandeAnnulee.Ligne ligne : commande.lignes()) {
			if (stocks.ajuster(ligne.produitId(), ligne.quantite()) == 0) {
				log.warn("Commande {} annulée : produit {} inconnu", commande.commandeId(), ligne.produitId());
			}
		}
	}

	public void masquer(Long id, Authentication appelant) {
		Produit produit = actif(id);
		if (!a(appelant, "ROLE_ADMIN")) exigerProprietaire(produit, appelant);
		produit.masquer();
		evenements.publishEvent(new ProduitSupprime(Evenements.nouvelId(), Instant.now(), id));
		// l'artisan n'est prevenu que si ce n'est pas lui qui retire
		if (!appelant.getName().equals(produit.getArtisanId())) {
			evenements.publishEvent(new ProduitRetire(Evenements.nouvelId(), Instant.now(), id,
					produit.getArtisanId(), produit.getNom()));
		}
	}

	// RESERVER : service Commandes (I-1). AJUSTER : artisan proprietaire du produit.
	public StockReponse modifierStock(Long id, OperationStock demande, Authentication appelant) {
		Produit produit = actif(id);
		int delta;
		if (demande.operation() == Operation.RESERVER) {
			if (!a(appelant, "ROLE_SERVICE_COMMANDES")) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservation réservée au service Commandes");
			}
			if (demande.quantite() <= 0) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La quantité à réserver doit être positive");
			}
			delta = -demande.quantite();
		} else {
			exigerProprietaire(produit, appelant);
			delta = demande.quantite();
		}
		if (stocks.ajuster(id, delta) == 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuffisant");
		}
		Stock stock = stocks.findByProduitId(id).orElseThrow();
		int apres = stock.getQuantiteDisponible();
		// I-9 : seulement quand le stock PASSE sous le seuil, pas a chaque vente suivante
		if (apres < stock.getSeuilAlerte() && apres - delta >= stock.getSeuilAlerte()) {
			evenements.publishEvent(new StockBas(Evenements.nouvelId(), Instant.now(), id, produit.getArtisanId(),
					apres, stock.getSeuilAlerte()));
		}
		return new StockReponse(id, apres);
	}

	private Categorie categorie(Long id) {
		return categories.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Catégorie inconnue"));
	}

	private void annoncer(Produit p, boolean nouveau) {
		evenements.publishEvent(new ProduitPublie(Evenements.nouvelId(), Instant.now(), p.getId(), p.getNom(),
				p.getDescription(), p.getPrix(), p.getCategorie().getId(), p.getCategorie().getNom(), p.getArtisanId(),
				p.getStatut().name(), java.util.List.copyOf(p.getImages()), nouveau));
	}

	private Produit actif(Long id) {
		return produits.findById(id).filter(p -> p.getStatut() == Produit.Statut.ACTIF)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable"));
	}

	private static boolean a(Authentication appelant, String role) {
		return appelant.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals(role));
	}

	private static void exigerProprietaire(Produit produit, Authentication appelant) {
		if (!a(appelant, "ROLE_ARTISAN") || !produit.getArtisanId().equals(appelant.getName())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce produit appartient à un autre artisan");
		}
	}

	private static ProduitReponse reponse(Produit p, int quantite) {
		return reponse(p, quantite, null);
	}

	private static ProduitReponse reponse(Produit p, int quantite, Integer seuilAlerte) {
		return new ProduitReponse(p.getId(), p.getNom(), p.getDescription(), p.getPrix(), java.util.List.copyOf(p.getImages()),
				p.getCategorie().getId(), p.getCategorie().getNom(), p.getArtisanId(), p.getStatut(), quantite,
				p.getDateCreation(), p.getDateModification(), seuilAlerte, p.getAdresseAtelier());
	}
}
