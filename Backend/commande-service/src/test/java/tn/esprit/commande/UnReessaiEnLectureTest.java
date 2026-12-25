package tn.esprit.commande;

import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.Test;
import tn.esprit.commande.client.UnReessaiEnLecture;

import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UnReessaiEnLectureTest {

	private static RetryableException panne(Request.HttpMethod methode) {
		Request requete = Request.create(methode, "http://catalogue-service", Map.of(), null, null, null);
		return new RetryableException(-1, "connexion refusee", methode, (Date) null, requete);
	}

	@Test
	void uneSeuleRepriseEtJamaisSurLaReservation() {
		var lecture = new UnReessaiEnLecture();
		assertDoesNotThrow(() -> lecture.continueOrPropagate(panne(Request.HttpMethod.GET)));
		assertThrows(RetryableException.class, () -> lecture.continueOrPropagate(panne(Request.HttpMethod.GET)));
		assertThrows(RetryableException.class,
				() -> new UnReessaiEnLecture().continueOrPropagate(panne(Request.HttpMethod.PATCH)));
	}
}
