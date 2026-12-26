# E-commerce artisans tunisiens : service Commandes

## Prérequis
Java 17, Maven, Node.js 22, RabbitMQ (avec Erlang), Keycloak 26.

## Démarrage (dans cet ordre)
1. RabbitMQ.
2. Keycloak : copier `Keycloak/artisans-realm.json` dans `data/import/`, puis `bin\kc.bat start-dev --http-port=8180 --import-realm`
3. `Backend/eureka-server`, `Backend/commandes-service`, `Backend/api-gateway` : `mvn spring-boot:run` dans chacun.
4. `Frontend` : `npm install` puis `npm start`, ouvrir http://localhost:4200 (client1 / client1).

## API
Swagger : http://localhost:8082/swagger-ui.html (bouton Authorize avec un jeton).

| Méthode | URI | Rôle |
|---|---|---|
| GET | /paniers/me | Panier actif |
| POST | /paniers/me/lignes | Ajouter ou modifier un produit |
| DELETE | /paniers/me/lignes/{produitId} | Retirer un produit |
| POST | /commandes | Valider le panier |
| GET | /commandes et /commandes/{id} | Consulter |
| POST | /commandes/{id}/annulation | Annuler |
| GET | /commandes/verification-achat | Interne (rôle `service`) |

## Événements (échange `artisans.events`)
Publiés : `commande.payee`, `commande.annulee`. Consommé : `livraison.terminee` avec `{"commandeId":1}`.

## Soutenance : points à expliquer
- Base propre au service, prix copié dans la ligne de commande.
- Paiement hors transaction : en cas de panne, la commande reste en attente.
- Catalogue et Paiement : appels synchrones ; Livraison : événements asynchrones.
- Gateway : point d'entrée unique ; Eureka : découverte ; Keycloak : jeton JWT.

## Limites
Catalogue et Paiement simulés (OpenFeign à brancher quand leurs API seront prêtes). Pas de nouvelle tentative d'envoi des événements, ni de libération automatique du stock. MySQL : profil `mysql`. Docker : plus tard.
