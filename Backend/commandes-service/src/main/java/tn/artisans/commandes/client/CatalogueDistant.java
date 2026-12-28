package tn.artisans.commandes.client;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tn.artisans.commandes.service.ErreurMetier;

/** Le vrai Catalogue derrière le contrat attendu par Commandes. */
@Slf4j @Component @RequiredArgsConstructor
public class CatalogueDistant implements CatalogueClient {
    private final CatalogueApi api;

    @Override
    public Produit consulter(Long id) {
        try {
            var p = api.produit(id);
            return new Produit(p.id(), p.nom(), p.prix(), p.quantiteDisponible(), p.adresseAtelier());
        } catch (FeignException e) {
            throw erreur(e);
        }
    }

    // Jamais rejoué : si la réponse se perd, recommencer retirerait le stock deux fois
    @Override
    public void reserver(Long id, int quantite) {
        try {
            api.modifierStock(id, new CatalogueApi.OperationStock("RESERVER", quantite));
        } catch (FeignException e) {
            throw erreur(e);
        }
    }

    private ErreurMetier erreur(FeignException e) {
        if (e.status() == 404) return new ErreurMetier(HttpStatus.NOT_FOUND, "Produit inconnu");
        if (e.status() == 409) return new ErreurMetier(HttpStatus.CONFLICT, "Stock insuffisant");
        log.error("Appel au Catalogue en échec", e);
        return new ErreurMetier(HttpStatus.SERVICE_UNAVAILABLE, "Catalogue indisponible");
    }
}
