# Microservice Notifications (M5)

Plateforme e-commerce d'artisans tunisiens. Ce service **transforme les événements métier**
(commande payée, colis livré...) **en notifications** consultables dans l'application par les
clients, les artisans et les livreurs.

Il ne gère **pas** : produits et stocks (Catalogue), commandes (Commandes), paiements (Paiement),
transport des colis (Livraison), authentification (Keycloak).

| Élément | Valeur |
|---|---|
| Nom Eureka | `notification-service` |
| Port | `8086` (8085 est celui de la Gateway) |
| Stack | Spring Boot 4.1.2, Java 17, Spring Cloud 2025.1.4 (comme Livraison) |
| Base | MySQL `notification_db`, propre au service (H2 en mémoire en mode autonome) |
| Communication | Reçoit des événements **RabbitMQ** (asynchrone) ; expose une **API REST** au front-end |
| Sécurité | OAuth2 Resource Server, jetons **Keycloak**, rôles `user` / `admin` |

## Correspondance avec les chapitres du cours

| Chapitre | Où le trouver dans le projet |
|---|---|
| 2 - REST | `controller/`, `dto/`, codes 200/201/400/404/409 (`GlobalExceptionHandler`), Swagger (`OpenApiConfig`) |
| 3 - Microservices | Responsabilité unique, base propre, références externes sans clé étrangère (`destinataireId`, `commandeId`) |
| 4 - Discovery + Actuator | Serveur `Backend/eureka-server`, client Eureka, `/actuator/health` avec l'indicateur `notifications` (`NotificationHealthIndicator`) |
| 5 - API Gateway | `Backend/api-gateway` : routes dynamiques `lb://`, CORS, Random, Swagger unifié, circuit breaker |
| 7 - Asynchrone | `RabbitMQConfig`, `EvenementListener`, file d'erreurs (DLQ), idempotence |
| 8 - Sécurité | `Backend/keycloak` (realm `tunicraft`), Gateway et microservice sécurisés ; `SecurityConfig` : validation JWT, rôles Keycloak, `/me` basé sur le `sub` du jeton |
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

Documentation : `http://localhost:8086/swagger-ui.html`, ou via la Gateway `http://localhost:8085/swagger-ui.html` (bouton *Authorize* : coller un jeton Keycloak).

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
- Rôles du realm `tunicraft` : `CLIENT`, `ARTISAN`, `LIVREUR` et `FOURNISSEUR` ont les droits `user`, `ADMIN` les droits `admin`.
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

H2 en mémoire, sans Eureka ni RabbitMQ. Vérifier `http://localhost:8086/actuator/health`.

### 2. Mode intégration : avec MySQL, RabbitMQ, Keycloak, Eureka

Ordre de démarrage : **MySQL → RabbitMQ → Keycloak → Eureka (8761) → Notifications → Gateway (8085)**.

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

Prérequis : Docker Desktop démarré, Keycloak (8089) et Eureka (8761) lancés sur le PC.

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
- **Keycloak** : le conteneur télécharge les clés via `host.docker.internal:8089` (`KEYCLOAK_URL`),
  mais vérifie que le jeton a été émis par `localhost:8089` (`KEYCLOAK_ISSUER_URL`), l'adresse
  utilisée par Postman. Sans cette distinction, tous les appels seraient refusés (401).

Commandes utiles : `docker compose ps`, `docker compose logs -f notification-service`,
`docker compose down` (ajouter `-v` pour effacer les données).

### 4. Atelier « Micro Service avec Docker » (image seule, Docker Hub, KillerCoda)

**Partie I : image et conteneur seuls.** Pas besoin de `mvn clean install` avant : la première étape
du Dockerfile compile le jar dans Docker (variante améliorée du `FROM eclipse-temurin:17` + `ADD target/...jar`
de l'atelier). Sans variables d'environnement, le service démarre en mode autonome (H2, sans RabbitMQ ni Eureka).

```powershell
docker build -t notification-service .
docker run -d -p 8095:8086 --name notificationContainer notification-service
docker ps
```

- `8095` : port côté PC (ou cloud) ; `8086` : port de l'application dans le conteneur.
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
docker run -d -p 8082:8086 --name notification1 <utilisateur>/notification-service:v1.0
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

28 tests : format du groupe, suggestions et refus, génération des messages, idempotence, échecs et relance, sécurité (401/403/404),
validation (400/409), conversion du JSON reçu de RabbitMQ.

## Architecture complète (Eureka, Gateway, Keycloak, front)

```powershell
cd Backend
docker compose up -d --build
```

| Conteneur | Adresse | Rôle |
|---|---|---|
| `front` | http://localhost:4200 | Angular, servi par nginx |
| `api-gateway` | http://localhost:8085 | Seul point d'entrée de l'API |
| `eureka-server` | http://localhost:8761 | Annuaire des services |
| `keycloak` | http://localhost:8089 | Realm `tunicraft` importé au démarrage |
| `rabbitmq` | http://localhost:15672 | Broker |
| `notification-db` | port 3307 | MySQL de Notifications |
| `notification-service` | non publié | Accessible par la Gateway seulement |

Comptes de test : `client`, `artisan`, `admin` (mots de passe dans `Backend/keycloak/tunicraft-realm.json`).
Ne pas lancer en même temps le `docker-compose.yml` du dossier `notification-service` : mêmes ports.

`eureka-server`, `api-gateway` et `keycloak` partent des projets communs de la branche `catalogue`
(Moetez Ben Attia), complétés ici pour Notifications.

```
Angular ──jeton──► Gateway ──lb://notification-service──► Notifications ──► MySQL
   │                  │ vérifie le jeton                       ▲
   └─► Keycloak       └─► Eureka (adresses)                    │
                          Commandes / Livraison / Intelligence ──► RabbitMQ
```

### Résultats des ateliers

**Eureka : deux instances** (`docker compose up -d --scale notification-service=2`)

![Deux instances dans Eureka](../../Documentation/captures-notifications/eureka-deux-instances.jpg)

**Actuator et Eureka.** MySQL arrêté : l'instance passe de UP à DOWN (en moins de 2 minutes, le temps que la connexion
expire). MySQL relancé : elle repasse UP (environ 30 s).

**Gateway, question 2.b : l'algorithme par défaut est Round Robin.** Sur 16 requêtes, les deux instances alternent
exactement (fin de l'adresse IP, log de `InstanceLoggingFilter`) :

```
round-robin : 9 8 9 8 9 8 9 8 9 8 9 8 9 8 9 8
random      : 9 8 9 9 9 9 8 8 8 9 8 9 8 9 9 8
```

**Gateway, question 3 : Random** est appliqué uniquement à `notification-service` (`NotificationLoadBalancerConfig`).
Pour comparer : `LB_NOTIFICATION=round-robin` avant `docker compose up -d api-gateway`.

**Gateway, partie 4 : Swagger unifié**

![Swagger via la Gateway](../../Documentation/captures-notifications/swagger-via-gateway.jpg)

L'entrée « Catalogue » ne répond que si `catalogue-service` est lancé.

**Postman** : `Documentation/Postman/Notifications-via-Gateway.postman_collection.json`
(22 requêtes, 35 vérifications, toutes par la Gateway). Importer, puis *Run collection*.

**Bonus, circuit breaker.** Service arrêté : les premiers appels attendent (5 s), puis le circuit s'ouvre et la réponse
de secours 503 arrive en 8 ms. Service relancé : rétabli après environ 10 s.

**Keycloak.** Sans jeton : 401. Client sur `/api/modeles` : 403. Admin : 200.

![Front Angular](../../Documentation/captures-notifications/front-notification.jpg)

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
