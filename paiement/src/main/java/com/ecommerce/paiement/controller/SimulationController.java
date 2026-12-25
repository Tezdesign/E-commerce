package com.ecommerce.paiement.controller;

import com.ecommerce.paiement.passerelle.PasserelleSimulee;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Outil de demonstration (atelier Actuator) : simuler une panne de la passerelle
 * pour observer /actuator/health et le passage UP -> DOWN dans Eureka.
 * A retirer ou a proteger (role ADMIN) avant une mise en production.
 */
@RestController
@RequestMapping("/simulation/passerelle")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Simulation", description = "Demonstration uniquement : simuler une panne de la passerelle")
public class SimulationController {

    private final PasserelleSimulee passerelle;

    public SimulationController(PasserelleSimulee passerelle) {
        this.passerelle = passerelle;
    }

    @PostMapping("/panne")
    @Operation(summary = "Mettre la passerelle simulee en panne")
    public Map<String, Object> panne() {
        passerelle.definirDisponibilite(false);
        return Map.of("passerelleDisponible", false);
    }

    @PostMapping("/retablir")
    @Operation(summary = "Retablir la passerelle simulee")
    public Map<String, Object> retablir() {
        passerelle.definirDisponibilite(true);
        return Map.of("passerelleDisponible", true);
    }

    @GetMapping
    @Operation(summary = "Etat de la passerelle simulee")
    public Map<String, Object> etat() {
        return Map.of("passerelleDisponible", passerelle.estDisponible());
    }
}
