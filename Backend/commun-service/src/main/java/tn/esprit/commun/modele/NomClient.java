package tn.esprit.commun.modele;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

// Le nom d'un client, repris de son jeton Keycloak quand il se sert de la boutique
@Document("noms")
public record NomClient(@Id String id, String nom) {
}
