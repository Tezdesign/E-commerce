package tn.artisans.commandes.client;

import feign.FeignException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaiementDistantTest {
    private final PaiementApi api = mock(PaiementApi.class);
    private final PaiementDistant paiement = new PaiementDistant(api);

    private boolean payer() {
        return paiement.payer(4L, "sub", BigDecimal.TEN, "E_DINAR", "commande-4");
    }

    @Test
    void payeSeulementSiLeServiceRepondReussie() {
        when(api.payer(eq("commande-4"), any()))
                .thenReturn(new PaiementApi.Transaction("REUSSIE"), new PaiementApi.Transaction("REFUSEE"));
        assertTrue(payer());
        assertFalse(payer());
    }

    @Test
    void servicePaiementEnPanneNeFaitPasEchouerLaCommande() {
        when(api.payer(any(), any())).thenThrow(mock(FeignException.class));
        assertFalse(payer());
    }
}
