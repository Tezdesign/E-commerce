package tn.artisans.commandes.client;
import java.math.BigDecimal;
/** Contrat attendu du service Paiement (à valider avec l'équipe). */
public interface PaiementClient {
    boolean payer(Long commandeId, String clientId, BigDecimal montant, String methode, String cleIdempotence);
}
