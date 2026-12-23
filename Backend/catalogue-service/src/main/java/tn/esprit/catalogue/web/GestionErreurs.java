package tn.esprit.catalogue.web;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

// Corps d'erreur uniforme de la fiche Catalogue : timestamp, status, message, details
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

	record Erreur(Instant timestamp, int status, String message, List<String> details) {
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String message = body instanceof ProblemDetail p ? p.getDetail()
				: ex instanceof org.springframework.web.ErrorResponse e ? e.getBody().getDetail() : "Requête invalide";
		List<String> details = ex instanceof MethodArgumentNotValidException v
				? v.getBindingResult().getFieldErrors().stream().map(f -> f.getField() + " : " + f.getDefaultMessage()).toList()
				: List.of();
		return new ResponseEntity<>(new Erreur(Instant.now(), status.value(), message, details), headers, status);
	}
}
