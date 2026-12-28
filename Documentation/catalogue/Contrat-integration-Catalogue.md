# Catalogue : contrat d'intégration

Ce que le Catalogue fournit déjà, et ce que chaque service doit faire de son côté pour s'y brancher.
Références : E3 (I-1, I-7, I-8, I-9) et fiche de conception du Catalogue.

- Nom Eureka : `catalogue-service` (port 8081), par la Gateway : `/catalogue/**`
- Jeton Keycloak (realm `tunicraft`) obligatoire sauf pour les lectures (`GET /produits/{id}`, `GET /categories`)
- Broker : RabbitMQ, messages JSON (`content_type: application/json`)
- Erreurs HTTP : `{ "timestamp", "status", "message", "details": [] }`

| Code | Avec | Mode | Côté Catalogue | À faire par l'autre service |
|---|---|---|---|---|
| I-1 | Commandes | REST (OpenFeign) | prêt | appeler les deux endpoints |
| I-7 | Service commun | événements | publiés | écouter la file `service-commun.produits` |
| I-8 | Commandes | événement | consommé | publier `CommandeAnnulée` |
| I-9 | Notifications | événement | publié | déclarer sa file et la lier |

## I-1 : Commandes appelle le Catalogue

`GET /produits/{id}` → 200 (dont `prix`, `quantiteDisponible`), 404 si inexistant ou retiré.
La réponse porte aussi `adresseAtelier` (facultative, publique, `null` sur les anciens produits) : Commandes la reprend comme adresse de collecte. En `POST`/`PUT /produits`, un champ absent conserve l'adresse connue.

`PATCH /produits/{id}/stock` avec `{ "operation": "RESERVER", "quantite": 2 }`
→ 200 `{ "produitId", "quantiteDisponible" }`, 400 quantité ≤ 0, 404, 409 stock insuffisant.

- Jeton : compte de service (Client Credentials) ayant le rôle `SERVICE_COMMANDES`.
- Feign ne sait envoyer `PATCH` qu'avec la dépendance `io.github.openfeign:feign-hc5`.
- Catalogue indisponible : refuser la commande (503) après un réessai ou via un circuit breaker.
  Ne réessayer que le `GET` : rejouer `RESERVER` peut retirer le stock deux fois.
- Exemple complet : `Backend/commande-service` (démonstration).

## I-7 et I-9 : événements publiés par le Catalogue

Échange `catalogue.events` (type `topic`, durable). Chaque consommateur déclare **sa** file et la lie
à la clé voulue. Un événement publié avant que la file existe est perdu.

- Service commun : sa file `service-commun.produits` (durable, sans argument, liée à `produit.*`) est déjà
  déclarée par le Catalogue. Les événements y attendent tant que le service est arrêté ou pas encore développé.
- Messagerie arrêtée : le Catalogue garde les événements en base et les envoie au retour du broker.
- Un même événement peut arriver deux fois : ignorer un `eventId` déjà traité.
- Renommer une catégorie republie `produit.modifie` pour chacun de ses produits.
- `POST /produits/republication` (rôle ADMIN, réponse 202 `{"produits": n}`) republie tous les produits, masqués
  compris, en `produit.modifie` : pour remplir ou reconstruire la recherche.

| Clé de routage | Consommateur | Contenu |
|---|---|---|
| `produit.cree`, `produit.modifie` | Service commun | `eventId, occurredAt, produitId, nom, description, prix, categorieId, categorieNom, artisanId, statut, images` |
| `produit.supprime` | Service commun | `eventId, occurredAt, produitId` |
| `stock.bas` | Notifications | `eventId, occurredAt, produitId, artisanId, quantiteDisponible, seuilAlerte` |

- Le service commun ignore les produits dont `statut` n'est pas `ACTIF`.
- `stock.bas` part une seule fois, quand le stock passe sous le seuil.

## I-8 : Commandes publie, le Catalogue libère le stock

Échange `commandes.events` (type `topic`, **durable**), clé `commande.annulee` :

```json
{ "eventId": "uuid", "commandeId": 12, "lignes": [ { "produitId": 3, "quantite": 2 } ] }
```

- Les `lignes` sont obligatoires : le Catalogue ne garde pas la trace des réservations.
- Un message invalide ou en échec répété va dans `catalogue.commande-annulee.dlq`.
- Limite connue : un même événement reçu deux fois remet le stock deux fois.

## À confirmer en équipe

1. Commandes : nom de l'échange, clé et contenu de `CommandeAnnulée` (les lignes sont à reporter dans E3).
2. Commandes : annulation des commandes impayées après un délai (c'est ce qui libère le stock bloqué).
3. Notifications : format de `stock.bas`.
4. Keycloak : un realm commun `tunicraft` (`Backend/keycloak/tunicraft-realm.json`).
