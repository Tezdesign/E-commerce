package tn.esprit.artisans.avis.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import tn.esprit.artisans.avis.exception.VerificationIndisponibleException;

/** I-3 avec le vrai client Feign, contre un faux Commandes et un faux Keycloak (petit serveur HTTP local). */
@SpringBootTest(properties = "app.commandes.simulation=false")
class CommandesVerificateurTest {

    private enum Mode { NORMAL, ERREUR_500, TROP_LENT }

    private static final AtomicInteger appels = new AtomicInteger();
    private static volatile Mode mode;
    private static volatile String derniereRequete;
    private static volatile String autorisation;
    private static final HttpServer serveur = demarrer();

    @Autowired
    private AchatVerificateur verificateur;
    @Autowired
    private CircuitBreakerRegistry circuits;

    private static HttpServer demarrer() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            s.setExecutor(Executors.newCachedThreadPool());
            s.createContext("/realms/tunicraft/protocol/openid-connect/token", e -> repondre(e, 200,
                    "{\"access_token\":\"jeton-de-service\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
            s.createContext("/commandes/verification-achat", e -> {
                appels.incrementAndGet();
                derniereRequete = e.getRequestURI().toString();
                autorisation = e.getRequestHeaders().getFirst("Authorization");
                if (mode == Mode.TROP_LENT) {
                    try {
                        Thread.sleep(2500);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
                boolean achete = derniereRequete.contains("produitId=1");
                // Réponse exacte de commandes-service (record VerificationAchat)
                repondre(e, mode == Mode.ERREUR_500 ? 500 : 200,
                        achete ? "{\"achatConfirme\":true,\"commandeId\":154}"
                               : "{\"achatConfirme\":false,\"commandeId\":null}");
            });
            s.start();
            return s;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void repondre(HttpExchange e, int code, String json) throws IOException {
        byte[] corps = json.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(code, corps.length);
        e.getResponseBody().write(corps);
        e.close();
    }

    @DynamicPropertySource
    static void adresses(DynamicPropertyRegistry registre) {
        String url = "http://127.0.0.1:" + serveur.getAddress().getPort();
        registre.add("app.commandes.url", () -> url);
        registre.add("keycloak.url", () -> url);
    }

    @BeforeEach
    void reinitialiser() {
        mode = Mode.NORMAL;
        appels.set(0);
        circuits.circuitBreaker("commandes").reset();
    }

    @AfterAll
    static void arreter() {
        serveur.stop(0);
    }

    @Test
    void appelleCommandesAvecLeJetonDuCompteDeService() {
        assertThat(verificateur.verifier("client-1", 1L)).isEqualTo(new VerificationAchat(true, 154L));
        assertThat(derniereRequete).isEqualTo("/commandes/verification-achat?clientId=client-1&produitId=1");
        assertThat(autorisation).isEqualTo("Bearer jeton-de-service");
        assertThat(verificateur.verifier("client-1", 2L).achatConfirme()).isFalse();
    }

    @Test
    void commandesTropLentUnReessaiPuisIndisponible() {
        mode = Mode.TROP_LENT;
        assertThatThrownBy(() -> verificateur.verifier("client-1", 1L))
                .isInstanceOf(VerificationIndisponibleException.class);
        assertThat(appels.get()).isEqualTo(2);
    }

    @Test
    void leCircuitSOuvreApresPlusieursEchecs() {
        mode = Mode.ERREUR_500;
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> verificateur.verifier("client-1", 1L))
                    .isInstanceOf(VerificationIndisponibleException.class);
        }
        int avant = appels.get();
        mode = Mode.NORMAL;
        // Circuit ouvert : refus immédiat, sans appeler Commandes
        assertThatThrownBy(() -> verificateur.verifier("client-1", 1L))
                .isInstanceOf(VerificationIndisponibleException.class);
        assertThat(appels.get()).isEqualTo(avant).isEqualTo(4);
    }
}
