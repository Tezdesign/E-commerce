# Microservice Paiement - TuniCraft

Responsable : Tasnim Tlili. Capacite metier : **encaisser, rembourser et facturer**.
Spring Boot 4.1.2, Spring Cloud 2025.1.4 (client Eureka), Actuator, RabbitMQ (Spring AMQP), OpenFeign, securite Keycloak (OAuth2 Resource Server), Java 17, MySQL 8, springdoc-openapi 3.1 (Swagger UI).

## Demarrer

Ordre de demarrage : MySQL, RabbitMQ, Keycloak (8080), puis le serveur Eureka (port 8761), puis Paiement.

1. Demarrer MySQL sur `localhost:3306` (XAMPP ou WAMP), puis le projet `eureka-server`.
2. Creer la base et les donnees d'exemple :
   `mysql -u root -p < database/paiement_db.sql` (ou import dans phpMyAdmin).
3. Si besoin, adapter `spring.datasource.username` / `password` dans `src/main/resources/application.properties`.
4. Lancer : `mvn spring-boot:run` (ou Run sur `PaiementApplication`).
5. Ouvrir Swagger UI : http://localhost:8084/swagger-ui.html
   Contrat brut : http://localhost:8084/v3/api-docs

## Eureka et Actuator

- Nom dans Eureka : `PAIEMENT`, instance `paiement:8084`. Dashboard : http://localhost:8761
- Deuxieme instance : VM option `-Dserver.port=8094` (ou `mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8094`).
- `/actuator/health` : composants `db`, `diskSpace`, `discoveryComposite`, `passerelle` (HealthIndicator personnalise), `ping`.
- `/actuator/info`, `/actuator/metrics`, `/actuator/loggers` exposes.
- `eureka.client.healthcheck.enabled=true` : si MySQL ou la passerelle tombe, PAIEMENT passe DOWN dans Eureka.
- Simuler une panne de la passerelle : `POST /simulation/passerelle/panne`, puis `POST /simulation/passerelle/retablir`
  (outil de demonstration, a proteger avant la production). Pendant la panne, `POST /paiements` renvoie 503.

## Securite (Keycloak, realm `tunicraft`)

Chaque requete porte `Authorization: Bearer <jeton Keycloak>` (voir le dossier `keycloak/` du depot).

| Acces | Regle |
|---|---|
| Swagger, `/actuator/health`, `/actuator/info`, `POST /paiements/webhook` | libres |
| `/simulation/**`, `POST /paiements/{id}/remboursements`, autres endpoints Actuator | role `ADMIN` |
| Tout le reste | role `CLIENT` ou `ADMIN` |
| Un `CLIENT` | ne paie et ne consulte que pour lui-meme (nom Keycloak `cli-010` = client `CLI-010`), sinon 403 |

Sans jeton : 401 ; mauvais role ou donnees d'un autre client : 403 (Problem Details).

## OpenFeign : Paiement -> Commandes

Avant d'encaisser, Paiement appelle `GET /commandes/{id}` du service Eureka `commandes` (client `client/CommandeClient`) :

| Regle | Sinon |
|---|---|
| La commande existe | 404 |
| Elle appartient au client (`clientId`) | 403 |
| Elle est `EN_ATTENTE_PAIEMENT` | 409 |
| `montant` = `montantTotal` de la commande | 409 |
| Commandes arrete ou absent d'Eureka | 503 |
| JSON de Commandes illisible | 502 |

- Contrat suppose (a aligner a l'integration) : `{ "id", "clientId", "montantTotal", "statut" }`.
- Tester sans le vrai Commandes : lancer le projet `commandes-mock` (port 8086).
- `paiement.commandes.verification-active=false` : Paiement fonctionne sans appeler Commandes.

## RabbitMQ

| File | Sens | Message (texte) |
|---|---|---|
| `paiementQueue` | Paiement publie (pour Notifications) | `PaiementConfirme : commande ..., client ..., transaction ..., montant ...`, idem `PaiementRefuse`, `PaiementRembourse` |
| `commandeAnnuleeQueue` | Paiement consomme (publie par Commandes) | l'identifiant de la commande, ex. `CMD-0001` -> remboursement automatique du reste |

- Publication apres le commit MySQL ; RabbitMQ en panne = paiement OK, notification perdue (journalisee).
- `management.health.rabbit.enabled=false` : une panne du broker ne fait pas passer PAIEMENT en DOWN.
- Tester le consommateur sans Commandes : http://localhost:15672 > Queues > commandeAnnuleeQueue > Publish message, payload `CMD-0001`.

## API (10 operations)

| Methode | URI | Role | Codes |
|---|---|---|---|
| POST | `/paiements` | Initier un paiement (en-tete `Idempotency-Key` obligatoire) | 201, 200, 400, 409 |
| GET | `/paiements` | Lister (pagination `page`, `size` ; filtres `commandeId`, `clientId`, `statut`) | 200, 400 |
| GET | `/paiements/{id}` | Detail d'une transaction | 200, 400, 404 |
| POST | `/paiements/{id}/remboursements` | Rembourser tout ou partie | 201, 400, 404, 409 |
| GET | `/paiements/{id}/remboursements` | Lister les remboursements d'un paiement | 200, 404 |
| GET | `/paiements/{id}/remboursements/{rid}` | Detail d'un remboursement | 200, 404 |
| POST | `/paiements/webhook` | Confirmation de la passerelle simulee | 200, 400, 404 |
| GET | `/factures` | Lister les factures (filtre `clientId`) | 200 |
| GET | `/factures/{id}` | Detail d'une facture | 200, 404 |
| GET | `/factures/{id}/pdf` | Telecharger la facture | 200, 404 |

Erreurs : format Problem Details (`application/problem+json`), sans trace Java ni SQL.

## Regles metier

- **Idempotence** : meme `Idempotency-Key` + meme contenu = meme transaction renvoyee (200), aucun nouveau debit.
  Meme cle + autre contenu = 409.
- **Une commande ne se paie qu'une fois** : 409 si une transaction EN_ATTENTE, REUSSIE ou REMBOURSEE_PARTIELLEMENT existe.
- **Passerelle simulee** : montant > 5000 TND refuse ; `VIREMENT` reste EN_ATTENTE jusqu'au webhook ; sinon accepte.
- **Facture** emise seulement si le paiement reussit : HT = TTC / 1,19 ; TVA = TTC - HT (montants au millime).
- **Remboursement** : seulement sur un paiement reussi ; le cumul ne depasse jamais le montant paye.

## Donnees d'exemple

| id | commande | client | montant | methode | statut |
|---|---|---|---|---|---|
| 1 | CMD-0001 | CLI-001 | 89.250 | CARTE_BANCAIRE | REUSSIE |
| 2 | CMD-0002 | CLI-002 | 45.000 | E_DINAR | REMBOURSEE_PARTIELLEMENT (15.000 rembourses) |
| 3 | CMD-0003 | CLI-001 | 7200.000 | CARTE_BANCAIRE | REFUSEE |
| 4 | CMD-0004 | CLI-003 | 120.000 | VIREMENT | EN_ATTENTE (reference SIM-VIR00004) |
| 5 | CMD-0005 | CLI-002 | 60.000 | CARTE_BANCAIRE | REMBOURSEE |

## Phase 2 (integration avec l'equipe)

- Keycloak : `clientId` lu dans le jeton JWT, reponses 401 / 403.
- Config Server.
- RabbitMQ : passer des messages texte a des messages JSON (DTO d'evenement) partages avec l'equipe.
- Commandes appelle `POST /paiements` par OpenFeign.
