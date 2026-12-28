package tn.esprit.commun.modele;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document("suggestions")
@CompoundIndex(def = "{'clientId': 1, 'envoyeeLe': -1}")
public record Suggestion(
		@Id String id,
		String clientId,
		List<Long> produitIds,
		@Indexed(expireAfter = "90d") Instant envoyeeLe) {
}
