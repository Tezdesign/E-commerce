package tn.esprit.commande.client;

import feign.Request;
import feign.RetryableException;
import feign.Retryer;
import org.springframework.stereotype.Component;

// Catalogue indisponible : un nouvel essai avant le 503. Jamais sur la reservation (PATCH) :
// si la reponse s'est perdue, la rejouer retirerait le stock deux fois.
@Component
public class UnReessaiEnLecture extends Retryer.Default {

	public UnReessaiEnLecture() {
		super(500, 500, 2); // 2 tentatives, 500 ms d'attente
	}

	@Override
	public void continueOrPropagate(RetryableException e) {
		if (e.method() != Request.HttpMethod.GET) {
			throw e;
		}
		super.continueOrPropagate(e);
	}

	@Override
	public Retryer clone() {
		return new UnReessaiEnLecture();
	}
}
