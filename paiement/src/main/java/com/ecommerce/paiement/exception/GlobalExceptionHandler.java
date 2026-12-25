package com.ecommerce.paiement.exception;

import com.ecommerce.paiement.entity.MethodePaiement;
import com.ecommerce.paiement.passerelle.ResultatPasserelle;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Traduit chaque exception en reponse "Problem Details" (RFC 9457),
 * Content-Type application/problem+json.
 * Aucune trace Java ni message SQL n'est renvoye au client : ils restent dans les logs.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ---------------------------------------------------------------- 404
    @ExceptionHandler(RessourceIntrouvableException.class)
    public ProblemDetail introuvable(RessourceIntrouvableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Ressource introuvable");
        return pd;
    }

    // ---------------------------------------------------------------- 409
    @ExceptionHandler(ConflitMetierException.class)
    public ProblemDetail conflit(ConflitMetierException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setTitle("Conflit avec l'etat actuel");
        return pd;
    }

    /** Filet de securite : deux requetes simultanees avec la meme cle d'idempotence. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrite(DataIntegrityViolationException ex) {
        log.warn("Violation de contrainte en base", ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "La requete entre en conflit avec une donnee deja enregistree (cle d'idempotence deja utilisee ?)");
        pd.setTitle("Conflit avec l'etat actuel");
        return pd;
    }

    // ---------------------------------------------------------------- 403
    @ExceptionHandler(AccesRefuseException.class)
    public ProblemDetail accesRefuse(AccesRefuseException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Acces refuse");
        return pd;
    }

    /** Refus d'une methode @PreAuthorize (ex. remboursement par un CLIENT) : 403 et non 500. */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail methodeRefusee(AccessDeniedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "Votre role ne permet pas cette operation.");
        pd.setTitle("Acces refuse");
        return pd;
    }

    // ---------------------------------------------------------------- erreurs distantes (OpenFeign)
    /** Commandes arrete, absent d'Eureka, ou en erreur 5xx (via CommandesErrorDecoder) : 503. */
    @ExceptionHandler(ServiceDistantIndisponibleException.class)
    public ProblemDetail serviceDistant(ServiceDistantIndisponibleException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        pd.setTitle("Service Commandes indisponible");
        return pd;
    }

    /** Connexion refusee ou delai depasse : le service ne repond pas du tout : 503. */
    @ExceptionHandler(RetryableException.class)
    public ProblemDetail serviceInjoignable(RetryableException ex) {
        log.warn("Appel Feign impossible : {}", ex.getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service Commandes est injoignable. La commande reste en attente de paiement ; reessayez plus tard.");
        pd.setTitle("Service Commandes indisponible");
        return pd;
    }

    /** Reponse de Commandes illisible pour CommandeDto (JSON different du contrat) : 502. */
    @ExceptionHandler(DecodeException.class)
    public ProblemDetail reponseIllisible(DecodeException ex) {
        log.warn("Reponse de Commandes illisible : {}", ex.getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "La reponse du service Commandes ne correspond pas au format attendu");
        pd.setTitle("Reponse distante invalide");
        return pd;
    }

    /** Toute autre erreur Feign non traduite : 503. */
    @ExceptionHandler(FeignException.class)
    public ProblemDetail feign(FeignException ex) {
        log.warn("Erreur Feign HTTP {} : {}", ex.status(), ex.getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Erreur lors de l'appel au service Commandes");
        pd.setTitle("Service Commandes indisponible");
        return pd;
    }

    // ---------------------------------------------------------------- 503
    @ExceptionHandler(PasserelleIndisponibleException.class)
    public ProblemDetail passerelleIndisponible(PasserelleIndisponibleException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        pd.setTitle("Passerelle de paiement indisponible");
        return pd;
    }

    // ---------------------------------------------------------------- 400 : regle metier
    @ExceptionHandler(RequeteInvalideException.class)
    public ProblemDetail invalide(RequeteInvalideException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("Requete invalide");
        return pd;
    }

    // ---------------------------------------------------------------- 400 : validation des champs
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        List<Map<String, String>> erreurs = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> Map.of("champ", e.getField(),
                        "message", e.getDefaultMessage() == null ? "valeur invalide" : e.getDefaultMessage()))
                .toList();
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "La requete contient " + erreurs.size() + " champ(s) invalide(s)");
        pd.setTitle("Donnees invalides");
        pd.setProperty("errors", erreurs);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(pd);
    }

    // ---------------------------------------------------------------- 400 : JSON illisible
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        String message = String.valueOf(ex.getMessage());
        String detail;
        if (message.contains(MethodePaiement.class.getSimpleName())) {
            detail = "Valeur non acceptee pour 'methode'. Valeurs possibles : "
                    + Arrays.toString(MethodePaiement.values());
        } else if (message.contains(ResultatPasserelle.class.getSimpleName())) {
            detail = "Valeur non acceptee pour 'resultat'. Valeurs possibles : "
                    + Arrays.toString(ResultatPasserelle.values());
        } else {
            detail = "Le corps de la requete est absent, n'est pas un JSON valide ou contient un type incorrect";
        }
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        pd.setTitle("Corps de requete illisible");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(pd);
    }

    // ---------------------------------------------------------------- 400 : parametre de mauvais type
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex,
                                                        HttpHeaders headers,
                                                        HttpStatusCode status,
                                                        WebRequest request) {
        String nom = (ex instanceof MethodArgumentTypeMismatchException m) ? m.getName() : ex.getPropertyName();
        String type = ex.getRequiredType() == null ? "attendu" : ex.getRequiredType().getSimpleName();
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Le parametre '" + nom + "' doit etre de type " + type + " (valeur recue : '" + ex.getValue() + "')");
        pd.setTitle("Parametre invalide");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(pd);
    }

    // ---------------------------------------------------------------- 400 : en-tete manquant
    @Override
    protected ResponseEntity<Object> handleServletRequestBindingException(ServletRequestBindingException ex,
                                                                          HttpHeaders headers,
                                                                          HttpStatusCode status,
                                                                          WebRequest request) {
        String detail = (ex instanceof MissingRequestHeaderException m)
                ? "L'en-tete '" + m.getHeaderName() + "' est obligatoire"
                : "Requete incomplete : un parametre ou un en-tete obligatoire est absent";
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        pd.setTitle("En-tete ou parametre manquant");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(pd);
    }

    // ---------------------------------------------------------------- 500
    @ExceptionHandler(Exception.class)
    public ProblemDetail inattendue(Exception ex) {
        log.error("Erreur inattendue", ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue. Reessayez plus tard.");
        pd.setTitle("Erreur interne");
        return pd;
    }
}
