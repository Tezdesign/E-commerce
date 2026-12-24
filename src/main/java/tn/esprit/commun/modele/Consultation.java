package tn.esprit.commun.modele;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("consultations")
@CompoundIndex(def = "{'clientId': 1, 'consulteLe': -1}")
public record Consultation(
		@Id String id,
		String clientId,
		Long produitId,
		Long categorieId,
		@Indexed(expireAfter = "90d") Instant consulteLe) {
}
