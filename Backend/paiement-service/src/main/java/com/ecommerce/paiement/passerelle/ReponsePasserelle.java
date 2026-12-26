package com.ecommerce.paiement.passerelle;

public record ReponsePasserelle(ResultatPasserelle resultat, String referenceExterne, String motif) {
}
