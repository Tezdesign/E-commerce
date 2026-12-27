# Microservice Avis (M6)

Plateforme e-commerce d'artisans tunisiens. Ce service gère les **avis des clients** (note de 1 à 5 et
commentaire), la **note moyenne** des produits et des artisans, les **signalements** et la **modération**.

Règle centrale : **seul un client qui a reçu le produit peut donner son avis**, une seule fois par produit.

Il ne gère **pas** : les produits (Catalogue), les commandes (Commandes), l'authentification (Keycloak).

| Élément | Valeur |
|---|---|
| Nom Eureka | `avis-service` |
| Port | `8088` |
| Stack | Spring Boot 4.1.2, Java 17, Spring Cloud 2025.1.4 (comme Notifications) |
| Base | MySQL `avis_db`, propre au service (H2 en mémoire en mode autonome) |
| Communication | **OpenFeign** vers Commandes (synchrone, I-3) ; **RabbitMQ** en émission et en réception (asynchrone) |
| Sécurité | OAuth2 Resource Server, jetons **Keycloak**, rôles `CLIENT`, `ARTISAN`, `ADMIN` |

## Lancer le service

| Mode | Il faut | Commande | Connexion |
|---|---|---|---|
| **Démo** | Java, Node.js | double-clic sur `demo-avis.cmd` à la racine du dépôt | un clic, sans mot de passe |
| **Complet** | Docker Desktop | `docker compose up -d --build` dans `Backend` | Keycloak |
| **Intégration à la main** | MySQL, RabbitMQ, Eureka, Keycloak démarrés | `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=integration"` | Keycloak |

Sans profil, le service démarre seul (H2, Commandes simulé) et attend des jetons Keycloak.

En mode complet : front http://localhost:4200, Swagger http://localhost:8085/swagger-ui.html,
Eureka http://localhost:8761, RabbitMQ http://localhost:15672 (guest / guest).
Comptes : `client` / `client123`, `amira` / `amira123`, `artisan` / `artisan123`, `admin` / `admin123`.

> Après le démarrage, la Gateway peut répondre 503 pendant environ une minute : c'est le temps que
> les annuaires Eureka se mettent à jour.

> **Profil `demo`** : `POST /api/demo/jeton/{login}` délivre un jeton sans mot de passe. Il n'existe que
> dans ce profil, et le service n'écoute alors que sur `127.0.0.1`. Ne jamais l'utiliser sur un serveur.

## Correspondance avec les chapitres du cours

| Chapitre | Où le trouver dans le projet |
|---|---|
| 2 - REST | `controller/`, `dto/`, codes 200/201/204/400/401/403/404/409/503 (`GlobalExceptionHandler`), Swagger (`OpenApiConfig`) |
| 3 - Microservices | Responsabilité unique, base propre, références externes sans clé étrangère (`produitId`, `clientId`, `commandeId`) |
| 4 - Discovery + Actuator | `Backend/eureka-server`, client Eureka, `/actuator/health` avec l'indicateur `avis` |
| 5 - API Gateway | `Backend/api-gateway` : routes `lb://avis-service`, CORS, Swagger unifié, circuit breaker et repli |
| 6 - Synchrone | `client/` : OpenFeign vers Commandes, délais courts, 1 nouvel essai, circuit breaker Resilience4j |
| 7 - Asynchrone | `event/`, `RabbitMQConfig` : émission `avis.publie`, réception `produit.*`, file d'erreurs (DLQ) |
| 8 - Sécurité | `SecurityConfig` : validation JWT, rôles Keycloak ; jeton `client_credentials` pour appeler Commandes |
| 9 - Docker | `Dockerfile` (2 étapes, utilisateur non root), `Backend/docker-compose.yml` |

## Modèle de données

```
Avis 1 ───── 0..* Signalement          Note (une ligne par produit : moyenne, nombreAvis)
(clientId, produitId) unique           ProduitReference (copie locale du Catalogue : nom, artisanId, actif)
                                       EvenementSortant (boîte d'envoi vers RabbitMQ)
```

```
PUBLIE ──3 signalements──► EN_MODERATION ──admin──► PUBLIE ou MASQUE
```

Un avis `EN_MODERATION` ou `MASQUE` n'est plus public et ne compte plus dans la moyenne.

**Pourquoi MySQL ?** Les données sont structurées et liées. La contrainte unique `(client_id, produit_id)`
interdit deux avis du même client sur un produit, même si deux requêtes arrivent en même temps.

## API REST

| Méthode | URI | Accès | Codes |
|---|---|---|---|
| GET | `/api/avis?produitId=&artisanId=&note=&tri=RECENTS&page=0&size=10` | public | 200, 400 |
| GET | `/api/avis/{id}` | public | 200, 404 |
| GET | `/api/produits/{id}/note` (moyenne, nombre, répartition) | public | 200, 404 |
| GET | `/api/produits/notes?artisanId=` | public | 200 |
| GET | `/api/artisans/{id}/note` | public | 200 |
| POST | `/api/avis` `{produitId, note, titre, commentaire}` | CLIENT | 201, 400, 401, 403, 409, 503 |
| GET | `/api/avis/me` | connecté | 200 |
| PUT | `/api/avis/{id}` | auteur | 200, 400, 403, 404 |
| DELETE | `/api/avis/{id}` | auteur, ADMIN | 204, 403, 404 |
| POST | `/api/avis/{id}/signalements` `{motif, precisions}` | connecté, sauf l'auteur | 201, 403, 409 |
| GET | `/api/avis/moderation?statut=EN_MODERATION` | ADMIN | 200 |
| GET | `/api/avis/{id}/signalements` | ADMIN | 200 |
| PATCH | `/api/avis/{id}/statut` `{statut: PUBLIE ou MASQUE}` | ADMIN | 200, 400, 404 |

`tri` : `RECENTS`, `MEILLEURES_NOTES`, `MOINS_BONNES_NOTES`.
`motif` : `INJURIEUX`, `HORS_SUJET`, `PUBLICITE`, `FAUX_AVIS`, `AUTRE`.

L'API `/api/simulation` (ADMIN) joue le rôle de Commandes et de Catalogue. Elle n'existe que si
`COMMANDES_SIMULATION=true`. Par la Gateway, son adresse est `/avis/api/simulation`, car
`/api/simulation` est la route de Notifications.

## Publier un avis : ce qui se passe

```
Client ──POST /api/avis──► Gateway ──► Avis ──GET /commandes/verification-achat──► Commandes
                                        │        (OpenFeign, jeton du compte de service)
              achat non livré : 403 ◄───┤
              Commandes en panne : 503 ◄┤
                                        ▼ dans une seule transaction
                            avis + nouvelle moyenne + événement en attente
                                        ▼ ensuite
                            RabbitMQ : exchange "avis.events", clé "avis.publie"
```

- **Pourquoi synchrone vers Commandes ?** La réponse décide si l'avis est accepté : le client doit la
  connaître tout de suite. En cas de panne, on refuse (503) plutôt que de publier un avis non vérifié.
- **Pourquoi une boîte d'envoi ?** L'événement est écrit dans la même transaction que l'avis, puis envoyé.
  Si RabbitMQ est arrêté, rien n'est perdu et le client n'attend pas.
- **Avis simultanés** : la ligne `Note` du produit est verrouillée pendant le calcul de la moyenne.

## Communication asynchrone (RabbitMQ)

| Sens | Exchange | Clé | Contenu |
|---|---|---|---|
| Émis | `avis.events` | `avis.publie` | `eventId`, `occurredAt`, `produitId`, `moyenne`, `nombreAvis`, `nouvelAvis`, `avisId`, `note`, `artisanId` |
| Reçu | `catalogue.events` | `produit.*` | nom et artisan du produit ; un produit retiré cache ses avis |

`avis.publie` part à **chaque** changement de note (nouvel avis, modification, suppression, modération).
`nouvelAvis` vaut `true` seulement pour un nouvel avis. Le service commun lit `produitId`, `moyenne` et `nombreAvis`.
Réception : file `avis.produits`, 3 essais, puis file d'erreurs.

## Brancher les services de l'équipe

1. **Commandes** : lancer Avis avec `COMMANDES_SIMULATION=false`. Commandes exige le rôle `service` :
   garder dans le realm commun ce rôle, le client `avis-service` et son compte de service.
2. **Gateway** : dans la branche d'intégration, les numéros `routes[3]` et `routes[4]` sont déjà pris
   (service commun, Commandes). Renuméroter les deux routes d'Avis lors de la fusion.
3. **Catalogue** : rien à changer, les événements `produit.*` sont écoutés dès que RabbitMQ est là.

## Variables d'environnement

| Variable | Défaut | Rôle |
|---|---|---|
| `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD` | `localhost`, `3306`, `root`, vide (comme XAMPP) | Base (profil `integration`) |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` | Broker |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Annuaire |
| `KEYCLOAK_URL`, `AVIS_CLIENT_SECRET` | `http://localhost:8089`, secret de développement | Jetons |
| `COMMANDES_SIMULATION` | `true` (`false` avec `integration`) | Achats simulés ou vrai appel |
| `DONNEES_DEMO` | `false` | Produits et avis fictifs (demande la simulation) |

La base doit être en `utf8mb4` (réglage par défaut de XAMPP et de MySQL 8) pour accepter l'arabe et les emojis.

## Tests

```powershell
.\mvnw.cmd test
```

27 tests : règles de l'API et rôles, appel à Commandes (panne, nouvel essai, jeton de service), événements,
publications simultanées, erreurs de base de données.

Postman : `Documentation/Postman/Avis-via-Gateway.postman_collection.json` (mode complet).
