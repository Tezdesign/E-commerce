package tn.esprit.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Reponse de secours du circuit breaker (atelier Gateway, bonus). */
@RestController
public class FallbackController {

	// Toutes les methodes HTTP : la requete d'origine (GET, PATCH...) est transmise telle quelle.
	// 503 et non 200 : le client doit savoir que la demande n'a pas ete traitee.
	@RequestMapping("/fallback/notification")
	public ProblemDetail notification() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
				"Service Notifications temporairement indisponible, reessayez dans un instant");
	}

	@RequestMapping("/fallback/avis")
	public ProblemDetail avis() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
				"Service Avis temporairement indisponible, reessayez dans un instant");
	}
}
