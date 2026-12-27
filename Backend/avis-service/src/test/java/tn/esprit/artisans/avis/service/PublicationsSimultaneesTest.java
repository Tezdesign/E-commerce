package tn.esprit.artisans.avis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.NoteResponse;
import tn.esprit.artisans.avis.simulation.CommandesSimulees;

/** Sans le verrou sur la note, deux avis publiés en même temps pourraient s'oublier l'un l'autre. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:simultane;DB_CLOSE_DELAY=-1")
class PublicationsSimultaneesTest {

    @Autowired
    private IAvisService avisService;
    @Autowired
    private INoteService noteService;
    @Autowired
    private CommandesSimulees commandes;

    @Test
    void vingtAvisEnMemeTempsEtLaMoyenneEstExacte() throws Exception {
        assertThat(lancer(20, i -> "client-" + i, 801L)).isEqualTo(20);
        NoteResponse note = noteService.noteProduit(801L);
        assertThat(note.nombreAvis()).isEqualTo(20);
        assertThat(note.moyenne()).isEqualTo(3.0); // quatre fois les notes 1 à 5
    }

    @Test
    void doubleClicUnSeulAvisEnregistre() throws Exception {
        assertThat(lancer(8, i -> "client-presse", 802L)).isEqualTo(1);
        assertThat(noteService.noteProduit(802L).nombreAvis()).isEqualTo(1);
    }

    /** Renvoie le nombre de publications réussies. */
    private int lancer(int nombre, java.util.function.IntFunction<String> client, long produitId) throws Exception {
        List<Callable<Boolean>> taches = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            String id = client.apply(i);
            int note = i % 5 + 1;
            commandes.livrer(id, produitId);
            taches.add(() -> {
                avisService.publier(new AvisRequest(produitId, note, null, "Avis"), new Lecteur(id, id, false));
                return true;
            });
        }
        ExecutorService threads = Executors.newFixedThreadPool(nombre);
        int reussies = 0;
        try {
            for (Future<Boolean> f : threads.invokeAll(taches)) {
                try {
                    f.get();
                    reussies++;
                } catch (java.util.concurrent.ExecutionException refusee) {
                    // 409 attendu pour un doublon
                }
            }
        } finally {
            threads.shutdownNow();
        }
        return reussies;
    }
}
