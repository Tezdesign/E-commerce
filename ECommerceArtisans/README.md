# E-commerce Artisans — Microservice Livraison

Microservice Spring Boot 4.1.2 / Java 17 qui gère la **livraison** des commandes de la plateforme
e-commerce d'artisans tunisiens : livreurs, tournées et suivi des livraisons.

## Place dans l'architecture (Prosit 2)

| Élément | Choix |
|---|---|
| Nom Eureka | `LIVRAISON` |
| Port | `8086` |
| Base de données | MySQL, **propre à ce service** (aucune clé étrangère vers les autres services) |
| Type de sous-domaine | Support (logistique) : ce n'est pas le cœur de métier de la plateforme |
| Contexte borné | **Livraison** : Livreur, Tournée, Livraison (langage propre : tournée, collecte, code de confirmation) |
| Lien avec Commande | par identifiant uniquement (`Livraison.commandeId`), jamais par jointure SQL |

## Ressources REST exposées

| Ressource | URI |
|---|---|
| Livreurs | `/api/livreurs` |
| Tournées | `/api/tournees` |
| Livraisons | `/api/livraisons` |
| Documentation | `http://localhost:8086/swagger-ui.html` |

## Communication

- **Synchrone (REST)** : les clients appellent l'API ci-dessus.
- **Asynchrone (RabbitMQ)** : à chaque changement d'état d'une livraison (affectée, collectée, en cours,
  livrée, échec, annulée), le service publie un message texte dans la queue durable **`livraisonQueue`**.
  Un futur service Notification (e-mail / SMS) la consommera sans que Livraison l'attende : une panne de
  RabbitMQ n'empêche pas d'enregistrer une livraison (l'erreur est seulement journalisée).

## Observabilité

- `GET /actuator/health` : état global, avec `db`, `diskSpace`, `ping` et le composant `livraison`
  (livreurs disponibles, tournées en cours). Le statut est transmis à Eureka.
- `GET /actuator/info` et `GET /actuator/metrics`.

## Sécurité (Keycloak + Gateway)

Livraison est un **OAuth2 Resource Server** : il valide les jetons JWT du realm `JobBoardKeycloack`
(`SecurityConfig`). Les clients passent par la **Gateway** (`http://localhost:8093`), qui valide déjà le jeton.

| Requête | Rôle exigé |
|---|---|
| `GET /api/**` | `user` ou `admin` |
| Actions du livreur : `collecter`, `demarrer`, `confirmer`, `echec` (livraison), `demarrer`, `terminer` (tournée), `PATCH /api/livreurs/{id}/disponibilite` | `user` ou `admin` |
| Création, affectation, annulation, modification, suppression | `admin` |
| `/actuator/health`, `/actuator/info`, Swagger | public |
| `/actuator/metrics` | `admin` |

Configuration Keycloak à faire (console d'administration) :
1. Realm **JobBoardKeycloack**.
2. Clients **gateway** (URL `http://localhost:8093`, *Client authentication* activé, *Service accounts roles* activé pour tester en Client Credentials) et **livraison-service** (*Direct access grants* activé).
3. Rôles **admin** et **user** ; utilisateurs *Ahmed* (admin) et *Amine* (user), mot de passe non temporaire, rôles assignés (Role mapping).
4. Postman : *Authorization → OAuth 2.0*, `token_endpoint` du realm, Client ID / Secret (onglet *Credentials*).
   - Sans jeton : `401 Unauthorized`. Avec le rôle `user` sur une création : `403 Forbidden`.
   - Un jeton *Client Credentials* du client `gateway` n'a des rôles que si vous en attribuez à son *service account*.

URL de Keycloak : `http://localhost:8089` par défaut, modifiable avec la variable d'environnement `KEYCLOAK_URL`.

## Lancer

Ordre de démarrage : **MySQL → RabbitMQ → Keycloak → Eureka Server (8761) → Livraison → Gateway (8093)**.

Vérifier : dashboard Eureka `http://localhost:8761`, puis créer un livreur, une tournée, une livraison,
et lire le message dans l'interface RabbitMQ `http://localhost:15672` (queue `livraisonQueue`).

## Équipe

_À compléter : noms des membres + captures (dashboard Eureka, /actuator/health, queue RabbitMQ)._
