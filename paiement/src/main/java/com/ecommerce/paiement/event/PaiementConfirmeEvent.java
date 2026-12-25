package com.ecommerce.paiement.event;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import com.ecommerce.paiement.entity.Transaction;

/**
 * Evenement PaiementConfirme (interaction I-6 du service intelligence).
 *
 * Publie sur l'echange "paiements.events" avec la cle "paiement.confirme",
 * uniquement quand une transaction passe a REUSSIE (argent reellement encaisse).
 *
 * Champs obligatoires pour le service intelligence : eventId, occurredAt, commandeId, montant.
 * Les autres champs sont informatifs.
 *
 * eventId est STABLE : "paiement-confirme-" + id de la transaction. Si le meme evenement
 * est redelivre, le consommateur reconnait le doublon.
 */
public record PaiementConfirmeEvent(
        String eventId,
        Instant occurredAt,
        String commandeId,
        BigDecimal montant,
        String devise,
        Long transactionId,
        String clientId,
        String methode) {

    public static PaiementConfirmeEvent de(Transaction t) {
        return new PaiementConfirmeEvent(
                "paiement-confirme-" + t.getId(),
                Instant.now(),
                t.getCommandeId(),
                t.getMontant().setScale(3, RoundingMode.HALF_UP),
                t.getDevise(),
                t.getId(),
                t.getClientId(),
                t.getMethode().name());
    }

    /**
     * JSON ecrit a la main : on ne change pas le convertisseur global du RabbitTemplate,
     * pour que les messages texte existants (paiementQueue) restent exactement identiques.
     */
    public String toJson() {
        return "{"
                + "\"eventId\":" + texte(eventId) + ","
                + "\"occurredAt\":" + texte(occurredAt.toString()) + ","
                + "\"commandeId\":" + texte(commandeId) + ","
                + "\"montant\":" + montant.toPlainString() + ","
                + "\"devise\":" + texte(devise) + ","
                + "\"transactionId\":" + transactionId + ","
                + "\"clientId\":" + texte(clientId) + ","
                + "\"methode\":" + texte(methode)
                + "}";
    }

    /** Chaine JSON echappee (guillemets, antislash, caracteres de controle) */
    private static String texte(String valeur) {
        if (valeur == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : valeur.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
