# Microservice Notifications (M5)

Plateforme e-commerce d'artisans tunisiens. Ce service **transforme les événements métier**
(commande payée, colis livré...) **en notifications** consultables dans l'application par les
clients, les artisans et les livreurs.

Il ne gère **pas** : produits et stocks (Catalogue), commandes (Commandes), paiements (Paiement),
transport des colis (Livraison), authentification (Keycloak).

| Élément | Valeur |
|---|---|
| Nom Eureka | `notification-service` |
| Port | `8085` |
| Stack | Spring Boot 4.1.2, Java 17, Spring Cloud 2025.1.4 (comme Livraison) |
| Base | MySQL `notification_db`, propre au service (H2 en mémoire en mode autonome) |
| Communication | Reçoit des événements **RabbitMQ** (asynchrone) ; expose une **API REST** au front-end |
| Sécurité | OAuth2 Resource Server, jetons **Keycloak**, rôles `user` / `admin` |

## Correspondance avec les chapitres du cours

| Chapitre | Où le trouver dans le projet |
|---|---|
| 2 - REST | `controller/`, `dto/`, codes 200/201/400/404/409 (`GlobalExceptionHandler`), Swagger (`OpenApiConfig`) |
| 3 - Microservices | Responsabilité unique, base propre, références externes sans clé étrangère (`destinataireId`, `commandeId`) |
| 4 - Discovery + Actuator | Client Eureka, `/actuator/health` avec l'indicateur `notifications` (`NotificationHealthIndicator`) |
| 5 - API Gateway | Routes à ajouter dans la Gateway (voir plus bas) |
| 7 - Asynchrone | `RabbitMQConfig`, `EvenementListener`, file d'erreurs (DLQ), idempotence |
| 8 - Sécurité | `SecurityConfig` : validation JWT, rôles Keycloak, `/me` basé sur le `sub` du jeton |
| 9 - Docker | `Dockerfile` (build en 2 étapes, utilisateur non root), `docker-compose.yml` (MySQL + RabbitMQ + service, volumes, healthchecks), image seule + Docker Hub + KillerCoda (section Docker) |

## Modèle de données

```
ModeleMessage 1 ───── 0..* Notification ───── 0..* NotificationVariable
(code unique)              (evenementId, destinataireId) unique
```

**Notification** : `id`, `destinataireId` (sub Keycloak), `commandeId`, `evenementId`, `type`,
`titre`, `contenu`, `statut`, `motifEchec`, `lue`, `dateCreation`, `dateLecture`, `modele`, `variables`.

**ModeleMessage** : `id`, `code` (unique, = type d'événement), `titreModele`, `contenuModele`
(avec variables `{{numeroCommande}}`), `actif`, `dateModification`.

**Statut** (technique) et **lue** (lecture) sont indépendants :

```
EN_ATTENTE ──► DISPONIBLE   (message généré, visible par le destinataire)
          └──► ECHEC        (modèle absent/inactif ou variable manquante ; visible par l'admin, relançable)
```

**Pourquoi MySQL ?** Les données sont structurées et liées (notification → modèle). La contrainte
unique `(evenement_id, destinataire_id)` garantit l'idempotence. Les notifications en échec doivent
survivre à un redémarrage pour être relancées. La base n'est utilisée que par ce service.

## API REST

Toutes les routes exigent un jeton Keycloak. `/me` = l'utilisateur du jeton : on ne peut lire que
ses propres notifications.

| Méthode | URI | Rôle | Codes |
|---|---|---|---|
| GET | `/api/notifications/me?lue=false&page=0&size=20` | user, admin | 200 |
| GET | `/api/notifications/me/non-lues/count` | user, admin | 200 |
| PATCH | `/api/notifications/me/lire-tout` | user, admin | 200 |
| GET, PUT | `/api/notifications/me/preferences` (`{"suggestions": true}`) | user, admin | 200, 400 |
| GET | `/api/notifications/{id}` | user (la sienne), admin | 200, 404 |
| PATCH | `/api/notifications/{id}/lire` | user, admin | 200, 404 |
| GET | `/api/notifications?statut=ECHEC&destinataireId=...` | admin | 200 |
| POST | `/api/notifications/{id}/relancer` | admin | 200, 404, 409 |
| GET | `/api/modeles` | admin | 200 |
| GET | `/api/modeles/{id}` | admin | 200, 404 |
| POST | `/api/modeles` | admin | 201, 400, 409 |
| PUT | `/api/modeles/{id}` | admin | 200, 400, 404, 409 |
| PATCH | `/api/modeles/{id}/activation?actif=false` | admin | 200, 404 |
| POST | `/api/simulation/evenements` (démonstration : publie un événement dans RabbitMQ) | admin | 202, 400 |

Pas de `DELETE` sur les modèles : on les **désactive**, pour garder l'historique cohérent.
Une notification d'un autre utilisateur renvoie **404** (et non 403) pour ne pas révéler qu'elle existe.

Documentation : `http://localhost:8085/swagger-ui.html` (bouton *Authorize* : coller un jeton Keycloak).

**Front Angular** : projet `notifications-front` (zip `notifications-front.zip`) (cloche, liste, administration, simulation).
Le service autorise les appels venant de `http://localhost:4200` (CORS, propriété `app.cors.allowed-origins`).

## Communication asynchrone (RabbitMQ)

```
Commandes / Livraison ──publient──► exchange topic "ecommerce.events"
                                         │  clés commande.*  livraison.*
                                         ▼
                              queue "notification.evenements" ──► Notifications
                                         │ échec après 3 tentatives
                                         ▼
                 "notification.evenements.dlx" ──► queue "notification.evenements.dlq"
```

Notifications **ne publie aucun événement** et **n'appelle aucun service** (pas d'OpenFeign) :
c'est un consommateur terminal, sa panne ne bloque jamais une commande ni une livraison.

### Contrat des événements (à respecter par les producteurs)

Publier en **JSON** (`content_type = application/json`) sur l'exchange `ecommerce.events` :

```json
{
  "evenementId": "5b1c8e0a-1111-2222-3333-444455556666",
  "type": "COMMANDE_PAYEE",
  "destinataireIds": ["<sub Keycloak du client>"],
  "commandeId": 154,
  "donnees": { "numeroCommande": "CMD-154" },
  "dateEvenement": "2026-12-19T10:15:00Z"
}
```

| Type | Producteur | Clé de routage conseillée | Variables du modèle |
|---|---|---|---|
| `COMMANDE_PAYEE` | Commandes | `commande.payee` | `numeroCommande` |
| `COMMANDE_A_PREPARER` (pour les artisans) | Commandes | `commande.a-preparer` | `numeroCommande` |
| `COMMANDE_ANNULEE` | Commandes | `commande.annulee` | `numeroCommande` |
| `LIVRAISON_AFFECTEE` | Livraison | `livraison.affectee` | `commandeId`, `codeSuivi` |
| `LIVRAISON_COLLECTEE` | Livraison | `livraison.collectee` | `codeSuivi` |
| `LIVRAISON_EN_COURS` | Livraison | `livraison.en-cours` | `codeSuivi` |
| `LIVRAISON_LIVREE` | Livraison | `livraison.livree` | `codeSuivi` |
| `LIVRAISON_ECHEC` | Livraison | `livraison.echec` | `codeSuivi` |
| `LIVRAISON_ANNULEE` | Livraison | `livraison.annulee` | `codeSuivi` |

`commandeId` est automatiquement disponible comme variable `{{commandeId}}`.

> **À changer côté Livraison** : le service publie aujourd'hui une chaîne de texte dans
> `livraisonQueue`. Il doit publier ce JSON sur `ecommerce.events` (avec `clientId` dans
> `destinataireIds`) pour que Notifications puisse le traiter.

### Événements au format du groupe (fiche du service intelligence)

Le service comprend aussi le format retenu par le groupe : `eventId`, `clientId`, un exchange (topic,
durable) par service émetteur, et **le type donné par la clé de routage**. File : `notification.groupe`.

| Exchange | Clé | Champs lus | Notification créée |
|---|---|---|---|
| `commandes.events` | `commande.payee` | `eventId`, `commandeId`, `clientId` | Paiement confirmé |
| `commandes.events` | `commande.annulee` | `eventId`, `commandeId` | Commande annulée |
| `livraisons.events` | `livraison.terminee` | `eventId`, `commandeId` | Colis livré |
| `commun.events` | `suggestion.prete` | `eventId`, `clientId`, `produits[].nom` | Des idées pour vous |

- `clientId` est absent de deux événements : le client est retrouvé grâce à la notification
  « commande payée » de la même commande. S'il est inconnu : 3 essais, puis file d'erreurs.
- `numeroCommande` et `codeSuivi` sont lus s'ils sont présents, sinon remplacés par « n°154 ».
- Les autres champs (`occurredAt`, `lignes`...) sont ignorés.
- Les rôles `CLIENT` et `ARTISAN` donnent les mêmes droits que `user`. L'administration garde `admin`.
- Prévenir **l'artisan** d'une commande à préparer n'est pas possible avec ce format : `commande.payee`
  ne contient pas son identifiant.

**Refuser les suggestions** : `PUT /api/notifications/me/preferences` avec `{"suggestions": false}`.
Acceptées par défaut ; le refus ne bloque que les suggestions.

**Ajouter un type** : l'ajouter dans `TypeNotification` et `DataInitializer`. Sur une base MySQL déjà créée,
supprimer aussi les contraintes `notification_chk_1` et `modele_message_chk_1` (liste des types autorisés).

### Cas de panne

| Situation | Comportement |
|---|---|
| Notifications arrêté | Les messages restent dans la file durable, traités au redémarrage |
| MySQL indisponible | Exception → 3 essais au total (nouvelles tentatives après 2 s puis 4 s) → file d'erreurs (DLQ) |
| Événement reçu deux fois | Ignoré : contrainte unique `(evenementId, destinataireId)` |
| Événement incomplet (pas d'id, de type ou de destinataire) ou JSON illisible | Rejeté directement en DLQ, sans nouvel essai, journalisé |
| Modèle absent / inactif, variable manquante | Notification en `ECHEC` avec motif ; l'admin corrige le modèle puis `POST /relancer` |
| RabbitMQ indisponible | Côté producteur : prévoir une publication différée (outbox), sinon l'événement est perdu |

## Lancer le service

### 1. Mode autonome (validation 1) : rien à installer à part Java 17

```powershell
cd Backend/notification-service
./mvnw spring-boot:run
```

H2 en mémoire, sans Eureka ni RabbitMQ. Vérifier `http://localhost:8085/actuator/health`.

### 2. Mode intégration : avec MySQL, RabbitMQ, Keycloak, Eureka

Ordre de démarrage : **MySQL → RabbitMQ → Keycloak → Eureka (8761) → Notifications → Gateway (8093)**.

```powershell
./mvnw spring-boot:run "-Dspring-boot.run.profiles=integration"
```

Variables d'environnement facultatives : `MYSQL_HOST`, `MYSQL_USER`, `MYSQL_PASSWORD`,
`RABBITMQ_HOST`, `EUREKA_URL`, `KEYCLOAK_URL`, `KEYCLOAK_REALM`.

**Tester sans les autres services** : dans l'interface RabbitMQ (`http://localhost:15672`),
exchange `ecommerce.events` → *Publish message*, routing key `commande.payee`,
propriété `content_type = application/json`, puis coller le JSON ci-dessus.
La notification apparaît ensuite dans `GET /api/notifications/me` pour ce destinataire.

### 3. Docker

Prérequis : Docker Desktop démarré, Keycloak (8080) et Eureka (8761) lancés sur le PC.

```powershell
docker compose up --build
```

| Conteneur | Image | Rôle |
|---|---|---|
| `notification-db` | `mysql:8.4` | Base propre au service (port 3307 côté PC, volume persistant) |
| `rabbitmq` | `rabbitmq:4-management` | Broker + interface web 15672 (volume persistant) |
| `notification-service` | construite par le `Dockerfile` | Le microservice, profil `integration` |

- **Dockerfile en 2 étapes** : une image Maven compile le jar, puis seule une image JRE légère
  le reçoit (pas de Maven ni de sources dans l'image finale). L'application tourne avec un
  utilisateur non root.
- **Réseau compose** : le service joint MySQL et RabbitMQ par leur nom (`notification-db`, `rabbitmq`),
  et Eureka / Keycloak du PC par `host.docker.internal`.
- **Keycloak** : le conteneur télécharge les clés via `host.docker.internal:8080` (`KEYCLOAK_URL`),
  mais vérifie que le jeton a été émis par `localhost:8080` (`KEYCLOAK_ISSUER_URL`), l'adresse
  utilisée par Postman. Sans cette distinction, tous les appels seraient refusés (401).

Commandes utiles : `docker compose ps`, `docker compose logs -f notification-service`,
`docker compose down` (ajouter `-v` pour effacer les données).

### 4. Atelier « Micro Service avec Docker » (image seule, Docker Hub, KillerCoda)

**Partie I : image et conteneur seuls.** Pas besoin de `mvn clean install` avant : la première étape
du Dockerfile compile le jar dans Docker (variante améliorée du `FROM eclipse-temurin:17` + `ADD target/...jar`
de l'atelier). Sans variables d'environnement, le service démarre en mode autonome (H2, sans RabbitMQ ni Eureka).

```powershell
docker build -t notification-service .
docker run -d -p 8095:8085 --name notificationContainer notification-service
docker ps
```

- `8095` : port côté PC (ou cloud) ; `8085` : port de l'application dans le conteneur.
- Tester : `http://localhost:8095/actuator/health`, `/actuator/info`, `/swagger-ui.html`.
  Les routes `/api/...` répondent **401** sans jeton Keycloak : c'est la sécurité attendue.

**Partie II : Docker Hub.** Remplacer `<utilisateur>` par votre identifiant Docker Hub.

```powershell
docker login
docker tag notification-service <utilisateur>/notification-service:v1.0
docker push <utilisateur>/notification-service:v1.0
```

**Test en ligne sur KillerCoda** (Playgrounds → Ubuntu) :

```bash
docker pull <utilisateur>/notification-service:v1.0
docker run -d -p 8082:8085 --name notification1 <utilisateur>/notification-service:v1.0
docker ps
curl http://localhost:8082/actuator/health
curl http://localhost:8082/actuator/info
curl -i http://localhost:8082/api/notifications/me     # 401 : jeton obligatoire
```

Puis menu → *Traffic / Ports* → port personnalisé `8082` → *Access*, et ajouter
`/swagger-ui.html` à l'adresse pour afficher la documentation de l'API.
KillerCoda sert la page en **https** : grâce à `server.forward-headers-strategy=framework`,
Swagger appelle l'API en https (sans ce réglage : « Failed to fetch »). Sans Keycloak sur
KillerCoda, les routes `/api/...` répondent 401 : c'est normal.

### Tests

```powershell
./mvnw test
```

27 tests : format du groupe, suggestions et refus, génération des messages, idempotence, échecs et relance, sécurité (401/403/404),
validation (400/409), conversion du JSON reçu de RabbitMQ.

## Routes à ajouter dans la Gateway (chapitre 5)

```properties
spring.cloud.gateway.server.webflux.routes[3].id=notifications
spring.cloud.gateway.server.webflux.routes[3].uri=lb://notification-service
spring.cloud.gateway.server.webflux.routes[3].predicates[0]=Path=/api/notifications/**

spring.cloud.gateway.server.webflux.routes[4].id=modeles
spring.cloud.gateway.server.webflux.routes[4].uri=lb://notification-service
spring.cloud.gateway.server.webflux.routes[4].predicates[0]=Path=/api/modeles/**

# Documentation : /notification/v3/api-docs -> /v3/api-docs du service (portail Swagger unifié, atelier 6 partie 4)
spring.cloud.gateway.server.webflux.routes[5].id=notifications-docs
spring.cloud.gateway.server.webflux.routes[5].uri=lb://notification-service
spring.cloud.gateway.server.webflux.routes[5].predicates[0]=Path=/notification/v3/api-docs
spring.cloud.gateway.server.webflux.routes[5].filters[0]=RewritePath=/notification/(?<segment>.*), /$\{segment}
springdoc.swagger-ui.urls[0].name=Notifications
springdoc.swagger-ui.urls[0].url=/notification/v3/api-docs
```

Pour le portail unifié, la Gateway doit avoir `springdoc-openapi-starter-webflux-ui` et laisser passer
`/notification/v3/api-docs` sans jeton (`pathMatchers(...).permitAll()` dans sa `SecurityConfig`).

## Structure

```
notification-service/
├── src/main/java/tn/esprit/artisans/notification/
│   ├── config/       RabbitMQ, sécurité Keycloak, Swagger, modèles par défaut
│   ├── controller/   API REST
│   ├── dto/          objets renvoyés / reçus par l'API
│   ├── entity/       Notification, ModeleMessage, statuts
│   ├── event/        contrat JSON + consommateur RabbitMQ
│   ├── exception/    erreurs métier + ProblemDetail
│   ├── health/       indicateur Actuator
│   ├── repository/   Spring Data JPA
│   └── service/      logique métier + génération des messages
├── src/main/resources/
│   ├── application.properties              (autonome : H2)
│   └── application-integration.properties  (MySQL + RabbitMQ + Eureka)
├── Dockerfile
└── docker-compose.yml
```
