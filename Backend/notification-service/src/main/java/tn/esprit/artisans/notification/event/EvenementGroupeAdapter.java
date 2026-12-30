package tn.esprit.artisans.notification.event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.exception.EvenementInvalideException;
import tn.esprit.artisans.notification.repository.NotificationRepository;

/** Traduit un événement au format du groupe vers le format interne du service (EvenementMetier). */
@Component
public class EvenementGroupeAdapter {

    private static final Map<String, TypeNotification> TYPES = Map.of(
            "commande.payee", TypeNotification.COMMANDE_PAYEE,
            "commande.annulee", TypeNotification.COMMANDE_ANNULEE,
            "livraison.demarree", TypeNotification.LIVRAISON_EN_COURS,
            "livraison.terminee", TypeNotification.LIVRAISON_LIVREE,
            "suggestion.prete", TypeNotification.SUGGESTION_PRETE,
            "stock.bas", TypeNotification.STOCK_BAS,
            "retrait.produit", TypeNotification.PRODUIT_RETIRE);

    private static final int PRODUITS_AFFICHES = 3;
    private static final int LONGUEUR_NOM = 80;

    private final NotificationRepository repository;

    public EvenementGroupeAdapter(NotificationRepository repository) {
        this.repository = repository;
    }

    public EvenementMetier convertir(String cle, EvenementGroupe e) {
        TypeNotification type = TYPES.get(cle);
        if (type == null) {
            throw new EvenementInvalideException("Clé de routage inconnue : " + cle);
        }
        if (e.eventId() == null || e.eventId().isBlank()) {
            throw new EvenementInvalideException("eventId manquant (" + cle + ")");
        }
        return new EvenementMetier(e.eventId(), type, List.of(destinataire(cle, e)), e.commandeId(),
                variables(type, e), null);
    }

    /**
     * Le client est dans l'événement, sinon on le retrouve grâce à la notification
     * "commande payée" de la même commande, déjà enregistrée dans notre base.
     */
    private String destinataire(String cle, EvenementGroupe e) {
        // Stock bas et produit retiré : c'est l'artisan qui est prévenu, pas un client
        if ("stock.bas".equals(cle) || "retrait.produit".equals(cle)) {
            if (e.artisanId() == null || e.artisanId().isBlank()) {
                throw new EvenementInvalideException("artisanId manquant (" + cle + ")");
            }
            return e.artisanId();
        }
        if (e.clientId() != null && !e.clientId().isBlank()) {
            return e.clientId();
        }
        if (e.commandeId() == null) {
            throw new EvenementInvalideException("clientId et commandeId manquants (" + cle + ")");
        }
        // Client inconnu : l'exception déclenche de nouvelles tentatives (commande.payee peut arriver
        // un peu après), puis le message part en file d'erreurs.
        return repository.findFirstByCommandeIdAndTypeOrderByIdDesc(e.commandeId(), TypeNotification.COMMANDE_PAYEE)
                .map(Notification::getDestinataireId)
                .orElseThrow(() -> new IllegalStateException(
                        "Client inconnu pour la commande " + e.commandeId() + " (" + cle + ")"));
    }

    private Map<String, String> variables(TypeNotification type, EvenementGroupe e) {
        Map<String, String> v = new HashMap<>();
        if (e.numeroCommande() != null) {
            v.put("numeroCommande", e.numeroCommande());
        } else if (e.commandeId() != null) {
            v.put("numeroCommande", "n°" + e.commandeId());
        }
        if (e.codeSuivi() != null) {
            v.put("codeSuivi", e.codeSuivi());
        } else if ((type == TypeNotification.LIVRAISON_LIVREE || type == TypeNotification.LIVRAISON_EN_COURS)
                && e.commandeId() != null) {
            // "Votre colis {{codeSuivi}} a été livré" -> "Votre colis de la commande n°154 a été livré"
            v.put("codeSuivi", "de la commande n°" + e.commandeId());
        }
        if (e.produitId() != null) {
            v.put("produitId", e.produitId().toString());
        }
        if (e.nom() != null) {
            v.put("produit", e.nom());
        }
        if (e.quantiteDisponible() != null) {
            v.put("quantiteDisponible", e.quantiteDisponible().toString());
        }
        if (e.produits() != null) {
            String noms = nomsProduits(e.produits());
            if (!noms.isEmpty()) {
                v.put("produits", noms);
            }
        }
        return v;
    }

    /** "Tapis, Lampe, Vase et 7 autres" */
    private static String nomsProduits(List<EvenementGroupe.Produit> produits) {
        List<String> noms = produits.stream()
                .filter(p -> p != null && p.nom() != null && !p.nom().isBlank())
                .map(p -> p.nom().length() > LONGUEUR_NOM ? p.nom().substring(0, LONGUEUR_NOM) + "…" : p.nom())
                .toList();
        String debut = noms.stream().limit(PRODUITS_AFFICHES).collect(Collectors.joining(", "));
        int reste = noms.size() - PRODUITS_AFFICHES;
        return reste <= 0 ? debut : debut + " et " + reste + (reste == 1 ? " autre" : " autres");
    }
}
