package tn.artisans.commandes.service;
import tn.artisans.commandes.client.*;
import tn.artisans.commandes.dto.*;
import tn.artisans.commandes.model.*;
import tn.artisans.commandes.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.UUID;

@Service @RequiredArgsConstructor
public class CommandeService {
    private final CommandeRepository commandes;
    private final PanierRepository paniers;
    private final PanierService panierService;
    private final CatalogueClient catalogue;
    private final PaiementClient paiement;
    private final TransactionTemplate transaction;
    private final Evenements evenements;

    public Commande valider(String clientId, ValidationPanier demande) {
        Panier panier = panierService.actif(clientId);
        if (panier.getLignes().isEmpty()) throw new ErreurMetier(HttpStatus.BAD_REQUEST, "Le panier est vide");

        Commande c = new Commande();
        c.setClientId(clientId);
        c.setAdresseLivraison(demande.adresseLivraison());
        c.setDestinataireNom(demande.destinataireNom());
        c.setDestinataireTelephone(demande.destinataireTelephone());
        BigDecimal total = BigDecimal.ZERO;
        // Tout vérifier avant de réserver : sinon un refus à la 2e ligne laisserait la 1re réservée
        // ponytail: deux clients sur le dernier article au même instant passent encore ce contrôle ;
        // libérer les réservations déjà faites si cela arrive
        for (LigneCommande l : panier.getLignes()) {
            if (l.getQuantite() > catalogue.consulter(l.getProduitId()).stock())
                throw new ErreurMetier(HttpStatus.CONFLICT, "Stock insuffisant pour " + l.getNomProduit());
        }
        for (LigneCommande l : panier.getLignes()) {
            var produit = catalogue.consulter(l.getProduitId());
            catalogue.reserver(l.getProduitId(), l.getQuantite());
            // ponytail: une seule collecte par commande, le premier atelier connu ; une livraison
            // par artisan si les commandes mélangées deviennent courantes
            if (c.getAdresseCollecte() == null) c.setAdresseCollecte(produit.adresseAtelier());
            c.getLignes().add(new LigneCommande(null, produit.id(), produit.nom(), produit.prix(), l.getQuantite()));
            total = total.add(produit.prix().multiply(BigDecimal.valueOf(l.getQuantite())));
        }
        c.setMontantTotal(total);
        // La commande et le panier sont enregistrés ensemble (ACID)
        Commande enregistree = transaction.execute(t -> {
            panier.setStatut(StatutPanier.VALIDE);
            paniers.save(panier);
            return commandes.save(c);
        });
        // Paiement hors transaction : en cas d'échec, la commande reste en attente
        return encaisser(enregistree, demande.methodePaiement(), "commande-" + enregistree.getId());
    }
    /** Nouvel essai pour une commande restée en attente (refus, Paiement indisponible). */
    public Commande payer(String clientId, Long id, String methode) {
        Commande c = detail(clientId, id);
        if (c.getStatut() != StatutCommande.EN_ATTENTE_PAIEMENT)
            throw new ErreurMetier(HttpStatus.CONFLICT, "Commande non payable");
        // Une clé par essai : avec la même, Paiement rejouerait le refus précédent
        return encaisser(c, methode, "commande-" + id + "-" + UUID.randomUUID());
    }
    private Commande encaisser(Commande c, String methode, String cle) {
        if (paiement.payer(c.getId(), c.getClientId(), c.getMontantTotal(), methode, cle)) {
            c.setStatut(StatutCommande.PAYEE);
            c = commandes.save(c);
            evenements.publier("commande.payee", c);
        }
        return c;
    }
    public Page<Commande> lister(String clientId, StatutCommande statut, Pageable page) {
        return statut == null ? commandes.findByClientId(clientId, page)
                              : commandes.findByClientIdAndStatut(clientId, statut, page);
    }
    public Commande detail(String clientId, Long id) {
        Commande c = commandes.findById(id)
            .orElseThrow(() -> new ErreurMetier(HttpStatus.NOT_FOUND, "Commande introuvable"));
        if (!c.getClientId().equals(clientId)) throw new ErreurMetier(HttpStatus.FORBIDDEN, "Accès refusé");
        return c;
    }
    public Commande annuler(String clientId, Long id) {
        Commande c = detail(clientId, id);
        if (c.getStatut() == StatutCommande.LIVREE || c.getStatut() == StatutCommande.ANNULEE)
            throw new ErreurMetier(HttpStatus.CONFLICT, "Commande non annulable");
        if (Boolean.TRUE.equals(c.getColisCollecte()))
            throw new ErreurMetier(HttpStatus.CONFLICT, "Colis déjà collecté : la commande ne peut plus être annulée");
        c.setStatut(StatutCommande.ANNULEE);
        c = commandes.save(c);
        evenements.publier("commande.annulee", c);
        return c;
    }
    public VerificationAchat verifier(String clientId, Long produitId) {
        return commandes.findFirstByClientIdAndStatutAndLignesProduitId(clientId, StatutCommande.LIVREE, produitId)
            .map(c -> new VerificationAchat(true, c.getId()))
            .orElse(new VerificationAchat(false, null));
    }
}
