package tn.esprit.commande.web;

import feign.FeignException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

// Erreurs d'une communication distante : 404, 409, 502, 503
@RestControllerAdvice
public class GestionErreurs {

	private static final Logger log = LoggerFactory.getLogger(GestionErreurs.class);

	public record Erreur(Instant timestamp, int status, String message, List<String> details) {
	}

	@ExceptionHandler(FeignException.NotFound.class)
	ResponseEntity<Erreur> introuvable(FeignException e) {
		return erreur(HttpStatus.NOT_FOUND, "Produit introuvable dans le Catalogue");
	}

	@ExceptionHandler(FeignException.Conflict.class)
	ResponseEntity<Erreur> conflit(FeignException e) {
		return erreur(HttpStatus.CONFLICT, "Stock insuffisant");
	}

	@ExceptionHandler(DecodeException.class)
	ResponseEntity<Erreur> illisible(DecodeException e) {
		log.error("Réponse du Catalogue illisible", e);
		return erreur(HttpStatus.BAD_GATEWAY, "Réponse du Catalogue illisible");
	}

	// service arrete, absent d'Eureka (RetryableException, 503) ou jeton de service impossible a obtenir
	@ExceptionHandler({FeignException.class, OAuth2AuthorizationException.class})
	ResponseEntity<Erreur> indisponible(Exception e) {
		log.warn("Appel au Catalogue impossible : {}", e.getMessage());
		return erreur(HttpStatus.SERVICE_UNAVAILABLE, "Catalogue indisponible, réessayez plus tard");
	}

	private static ResponseEntity<Erreur> erreur(HttpStatus statut, String message) {
		return ResponseEntity.status(statut).body(new Erreur(Instant.now(), statut.value(), message, List.of()));
	}
}
