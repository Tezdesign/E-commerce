package tn.artisans.commandes.service;
import tn.artisans.commandes.client.CatalogueClient;
import tn.artisans.commandes.dto.AjoutLigne;
import tn.artisans.commandes.model.*;
import tn.artisans.commandes.repository.PanierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

@Service @RequiredArgsConstructor
public class PanierService {
    private final PanierRepository paniers;
    private final CatalogueClient catalogue;

    public Panier actif(String clientId) {
        return paniers.findFirstByClientIdAndStatut(clientId, StatutPanier.ACTIF).orElseGet(() -> {
            Panier p = new Panier();
            p.setClientId(clientId);
            return paniers.save(p);
        });
    }
    public Panier ajouter(String clientId, AjoutLigne demande) {
        var produit = catalogue.consulter(demande.produitId());
        if (demande.quantite() > produit.stock()) throw new ErreurMetier(HttpStatus.CONFLICT, "Stock insuffisant");
        Panier p = actif(clientId);
        p.getLignes().stream().filter(l -> l.getProduitId().equals(produit.id())).findFirst()
            .ifPresentOrElse(l -> l.setQuantite(demande.quantite()),
                () -> p.getLignes().add(new LigneCommande(null, produit.id(), produit.nom(), produit.prix(), demande.quantite())));
        p.setDateMiseAJour(LocalDateTime.now());
        return paniers.save(p);
    }
    public void retirer(String clientId, Long produitId) {
        Panier p = actif(clientId);
        if (!p.getLignes().removeIf(l -> l.getProduitId().equals(produitId)))
            throw new ErreurMetier(HttpStatus.NOT_FOUND, "Produit absent du panier");
        p.setDateMiseAJour(LocalDateTime.now());
        paniers.save(p);
    }
}
