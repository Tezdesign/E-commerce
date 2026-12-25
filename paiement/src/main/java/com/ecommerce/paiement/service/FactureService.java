package com.ecommerce.paiement.service;

import com.ecommerce.paiement.dto.FactureResponse;
import com.ecommerce.paiement.entity.Facture;
import com.ecommerce.paiement.entity.Transaction;
import com.ecommerce.paiement.exception.RessourceIntrouvableException;
import com.ecommerce.paiement.repository.FactureRepository;
import com.ecommerce.paiement.util.PdfSimple;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class FactureService {

    /** TVA tunisienne au taux normal : le montant paye est TTC. */
    static final BigDecimal TAUX_TVA = new BigDecimal("0.19");

    private final FactureRepository factureRepository;

    public FactureService(FactureRepository factureRepository) {
        this.factureRepository = factureRepository;
    }

    /** Emet la facture d'une transaction reussie : HT = TTC / 1,19 ; TVA = TTC - HT. */
    @Transactional
    public Facture emettre(Transaction t) {
        BigDecimal ttc = t.getMontant().setScale(3, RoundingMode.HALF_UP);
        BigDecimal ht = ttc.divide(BigDecimal.ONE.add(TAUX_TVA), 3, RoundingMode.HALF_UP);
        LocalDateTime maintenant = LocalDateTime.now();

        Facture f = new Facture();
        f.setTransaction(t);
        f.setCommandeId(t.getCommandeId());
        f.setClientId(t.getClientId());
        f.setMontantTTC(ttc);
        f.setMontantHT(ht);
        f.setTva(ttc.subtract(ht));
        f.setDateEmission(maintenant);
        f.setNumero(String.format("FAC-%d-%06d", maintenant.getYear(), t.getId()));
        return factureRepository.save(f);
    }

    @Transactional(readOnly = true)
    public List<FactureResponse> lister(String clientId) {
        List<Facture> factures = (clientId == null || clientId.isBlank())
                ? factureRepository.findAllByOrderByDateEmissionDesc()
                : factureRepository.findByClientIdOrderByDateEmissionDesc(clientId);
        return factures.stream().map(FactureResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public FactureResponse detail(Long id) {
        return FactureResponse.de(trouver(id));
    }

    @Transactional(readOnly = true)
    public byte[] pdf(Long id) {
        Facture f = trouver(id);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        return PdfSimple.generer(List.of(
                "TuniCraft - Facture " + f.getNumero(),
                "",
                "Date d'emission : " + f.getDateEmission().format(fmt),
                "Commande : " + f.getCommandeId(),
                "Client : " + f.getClientId(),
                "Transaction : " + f.getTransaction().getId(),
                "",
                "Montant HT  : " + f.getMontantHT() + " TND",
                "TVA (19 %)  : " + f.getTva() + " TND",
                "Montant TTC : " + f.getMontantTTC() + " TND",
                "",
                "Paiement simule - document de demonstration"
        ));
    }

    @Transactional(readOnly = true)
    public String numero(Long id) {
        return trouver(id).getNumero();
    }

    private Facture trouver(Long id) {
        return factureRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Facture " + id + " introuvable"));
    }
}
