package tn.artisans.commandes.web;
import tn.artisans.commandes.dto.*;
import tn.artisans.commandes.model.*;
import tn.artisans.commandes.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.CurrentSecurityContext;
import java.net.URI;

@RestController @RequiredArgsConstructor
public class CommandeController {
    private final PanierService paniers;
    private final CommandeService commandes;

    @GetMapping("/paniers/me")
    Panier panier(@CurrentSecurityContext(expression = "authentication.name") String client) { return paniers.actif(client); }

    @PostMapping("/paniers/me/lignes") @ResponseStatus(HttpStatus.CREATED)
    Panier ajouter(@CurrentSecurityContext(expression = "authentication.name") String client, @Valid @RequestBody AjoutLigne d) { return paniers.ajouter(client, d); }

    @DeleteMapping("/paniers/me/lignes/{produitId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void retirer(@CurrentSecurityContext(expression = "authentication.name") String client, @PathVariable Long produitId) { paniers.retirer(client, produitId); }

    @PostMapping("/commandes")
    ResponseEntity<Commande> valider(@CurrentSecurityContext(expression = "authentication.name") String client, @Valid @RequestBody ValidationPanier d) {
        Commande c = commandes.valider(client, d);
        return ResponseEntity.created(URI.create("/commandes/" + c.getId())).body(c);
    }
    @GetMapping("/commandes")
    Page<Commande> lister(@CurrentSecurityContext(expression = "authentication.name") String client,
                          @RequestParam(required = false) StatutCommande statut, Pageable page) {
        return commandes.lister(client, statut, page);
    }
    @GetMapping("/commandes/{id}")
    Commande detail(@CurrentSecurityContext(expression = "authentication.name") String client, @PathVariable Long id) { return commandes.detail(client, id); }

    @PostMapping("/commandes/{id}/annulation")
    Commande annuler(@CurrentSecurityContext(expression = "authentication.name") String client, @PathVariable Long id) { return commandes.annuler(client, id); }

    @PostMapping("/commandes/{id}/paiement")
    Commande payer(@CurrentSecurityContext(expression = "authentication.name") String client, @PathVariable Long id,
                   @Valid @RequestBody DemandePaiement d) {
        return commandes.payer(client, id, d.methodePaiement());
    }

    @GetMapping("/commandes/verification-achat")
    VerificationAchat verifier(@RequestParam String clientId, @RequestParam Long produitId) {
        return commandes.verifier(clientId, produitId);
    }
}
