package com.ecommerce.commandesmock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Endpoints simules du service Commandes.
 * - GET   /commandes/{id}                      : une commande (404 si inconnue)
 * - GET   /commandes                           : toutes les commandes
 * - PATCH /commandes/{id}/statut?statut=PAYEE  : changer le statut (test 3 de l'atelier)
 * Cas speciaux pour les tests :
 * - CMD-TEST-xxx : toujours EN_ATTENTE_PAIEMENT, 119.000 TND, client CLI-010 (collection Postman)
 * - CMD-BAD      : JSON illisible pour CommandeDto (test 502)
 */
@RestController
@RequestMapping("/commandes")
public class CommandeController {

    private final Map<String, Commande> commandes = new ConcurrentHashMap<>();

    @Value("${server.port}")
    private int port;

    public CommandeController() {
        // Alignees sur les donnees d'exemple de paiement_db.sql
        ajouter("CMD-0001", "CLI-001", "89.250", "PAYEE");
        ajouter("CMD-0002", "CLI-002", "45.000", "PAYEE");
        ajouter("CMD-0003", "CLI-001", "7200.000", "EN_ATTENTE_PAIEMENT"); // paiement refuse, peut etre retente
        ajouter("CMD-0004", "CLI-003", "120.000", "EN_ATTENTE_PAIEMENT"); // virement en attente
        ajouter("CMD-0005", "CLI-002", "60.000", "ANNULEE");
        // Commandes a payer pendant les tests
        ajouter("CMD-1001", "CLI-010", "119.000", "EN_ATTENTE_PAIEMENT");
        ajouter("CMD-1002", "CLI-010", "250.000", "EN_ATTENTE_PAIEMENT");
        ajouter("CMD-1003", "CLI-011", "75.500", "EN_ATTENTE_PAIEMENT");
    }

    private void ajouter(String id, String clientId, String montant, String statut) {
        commandes.put(id, new Commande(id, clientId, new BigDecimal(montant), statut));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> findById(@PathVariable String id) {
        System.out.println("[COMMANDES:" + port + "] GET /commandes/" + id);
        if ("CMD-BAD".equals(id)) {
            // montantTotal n'est pas un nombre : Paiement ne peut pas construire CommandeDto -> 502
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                    .body("{\"id\":\"CMD-BAD\",\"clientId\":\"CLI-010\",\"montantTotal\":\"cent dinars\",\"statut\":\"EN_ATTENTE_PAIEMENT\"}");
        }
        if (id.startsWith("CMD-TEST-")) {
            return ResponseEntity.ok(new Commande(id, "CLI-010", new BigDecimal("119.000"), "EN_ATTENTE_PAIEMENT"));
        }
        Commande c = commandes.get(id);
        return c == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(c);
    }

    @GetMapping
    public Collection<Commande> findAll() {
        return commandes.values();
    }

    @PatchMapping("/{id}/statut")
    public ResponseEntity<Commande> changerStatut(@PathVariable String id, @RequestParam String statut) {
        Commande c = commandes.get(id);
        if (c == null) {
            return ResponseEntity.notFound().build();
        }
        Commande modifiee = new Commande(c.id(), c.clientId(), c.montantTotal(), statut);
        commandes.put(id, modifiee);
        return ResponseEntity.ok(modifiee);
    }
}
