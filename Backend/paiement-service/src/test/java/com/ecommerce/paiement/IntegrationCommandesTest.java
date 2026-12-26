package com.ecommerce.paiement;

import com.ecommerce.paiement.consumer.CommandeAnnuleeConsumer;
import com.ecommerce.paiement.security.KeycloakRolesConverter;
import com.ecommerce.paiement.security.UtilisateurCourant;
import com.ecommerce.paiement.service.RemboursementService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/** Ce que le service Commandes envoie doit etre compris par Paiement. */
class IntegrationCommandesTest {

    @Test
    void leClientEstIdentifieParSonIdentifiantKeycloak() {
        String sub = "3f2a9c10-aaaa-bbbb-cccc-000000000001";
        Jwt jeton = Jwt.withTokenValue("t").header("alg", "none")
                .subject(sub).claim("preferred_username", "client").build();
        SecurityContextHolder.getContext().setAuthentication(new KeycloakRolesConverter().convert(jeton));
        try {
            UtilisateurCourant utilisateur = new UtilisateurCourant();
            assertEquals(sub, utilisateur.identifiantClient());
            utilisateur.verifierClient(sub);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void uneCommandeAnnuleeEnJsonDeclencheLeRemboursement() {
        RemboursementService remboursements = mock(RemboursementService.class);
        var consommateur = new CommandeAnnuleeConsumer(remboursements, JsonMapper.builder().build());

        consommateur.recevoirCommandeAnnulee(message("{\"commandeId\":2,\"clientId\":\"abc\",\"montant\":45.0}"));
        consommateur.recevoirCommandeAnnulee(message("{}"));

        verify(remboursements).rembourserCommandeAnnulee("2");
        verifyNoMoreInteractions(remboursements);
    }

    private static Message message(String corps) {
        return new Message(corps.getBytes(), new MessageProperties());
    }
}
