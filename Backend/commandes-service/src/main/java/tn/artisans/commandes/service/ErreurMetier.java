package tn.artisans.commandes.service;
import org.springframework.http.*;
import org.springframework.web.ErrorResponseException;
public class ErreurMetier extends ErrorResponseException {
    public ErreurMetier(HttpStatus statut, String detail) {
        super(statut, ProblemDetail.forStatusAndDetail(statut, detail), null);
    }
}
