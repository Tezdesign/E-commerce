# Plateforme e-commerce pour artisans tunisiens

Mini-projet AWD (Applications Web Distribuées), ESPRIT, année 2026-2027. Architecture microservices.

> Les sections marquées **À compléter** attendent des informations que seule l'équipe connaît (noms, liens, commande Docker finale).

## Sujet

Les artisans tunisiens n'ont pas de vitrine en ligne simple pour vendre leurs produits. La plateforme relie les artisans, les clients et les livreurs : l'artisan publie ses produits, le client commande et paie, le livreur achemine la commande, et chacun est informé à chaque étape.

- **Acteurs :** client, artisan (vendeur), livreur, administrateur.
- **Fonctionnalités principales :** publier et gérer des produits, parcourir et rechercher, passer commande, payer (paiement simulé), suivre la livraison, recevoir des notifications, laisser un avis.

## Équipe

**TuniCraft**, groupe *Digital Innovators*, encadré par M. Bilel May. Membres : Tasnim Tlili, Houssem Kanzari, Moetez Ben Attia, Firas Ncibii, Salim Ben Chaabeen, Dhia Arfaoui.

**À compléter** : le responsable de chaque microservice.

| Microservice | Responsable | Base |
|---|---|---|
| Catalogue | À compléter | MySQL |
| Commandes | À compléter | MySQL |
| Paiement | À compléter | MySQL |
| Livraison | À compléter | MySQL |
| Notifications | À compléter | MySQL |
| Avis | À compléter | MySQL |
| Service commun (recherche, recommandations) | Groupe | MongoDB |

## Architecture

Front-end, API Gateway (Spring Cloud Gateway), Keycloak, Eureka, Config Server, 7 microservices Spring Boot avec une base chacun (aucune base partagée), broker de messages (RabbitMQ), le tout dans Docker Compose.

![Architecture globale](Documentation/Diagrams/architecture-globale-horizontale.png)

### Interactions entre microservices

| Code | Interaction | Mode |
|---|---|---|
| I-1 | Commandes → Catalogue (vérifier et réserver le stock) | Synchrone (OpenFeign) |
| I-2 | Commandes → Paiement (déclencher le paiement) | Synchrone (OpenFeign) |
| I-3 | Avis → Commandes (vérifier qu'un achat existe) | Synchrone (OpenFeign) |
| I-4 | Commande payée | Asynchrone (broker) |
| I-5 | Livraison terminée | Asynchrone (broker) |
| I-6 | Notifications (e-mail, SMS) | Asynchrone (broker) |
| I-7 | Événements produit vers le service commun | Asynchrone (broker) |
| I-8 | Commande annulée | Asynchrone (broker) |
| I-9 | Stock bas | Asynchrone (broker) |

Détail des données, du mode de chaque interaction et de sa justification : [E3 et E4](Documentation/equipe/E3-E4-donnees-communication-architecture.docx).

## Structure du dépôt

```
Backend/                      un projet par microservice
  catalogue-service/
Frontend/                     application Web
Documentation/
  Diagrams/                   architecture, cas d'utilisation, API REST (endpoints/), interactions (interactions/)
  Presentation/               support de présentation
  equipe/                     documents d'équipe E1 à E4
  catalogue/                  fiches de conception (Catalogue, service commun)
  fiches-microservices/       fiches de conception (Commandes, Paiement, Livraison, Notifications, Avis)
README.md
```

## Lancement

### Catalogue

Prérequis : Java 17 ou plus, et un serveur MySQL sur `localhost:8889` (port par défaut de MAMP ; utilisateur `root`, mot de passe `root` ; la base `cataloguedb` est créée au démarrage). Maven n'est pas à installer, le wrapper `mvnw` est fourni. Autre serveur (par exemple MySQL sur 3306) : variables `DB_URL`, `DB_USER`, `DB_PASSWORD`.

```bash
cd Backend/catalogue-service
./mvnw spring-boot:run
```

Vérifier : `http://localhost:8081/actuator/health` répond `{"status":"UP"}`. Documentation de l'API : `http://localhost:8081/swagger-ui.html`.

### Service intelligence (`commun-service`)

Code hors de ce dépôt, dans le dossier `service-intelligence` placé à côté de celui du projet.

Prérequis : MongoDB sur `localhost:27017` (fourni par Docker), RabbitMQ, Eureka et Keycloak.

```bash
cd ../service-intelligence
docker compose up -d
./mvnw spring-boot:run
```

API : `http://localhost:8087/swagger-ui.html`, ou `http://localhost:8085/commun/...` par la Gateway. Les tests (`./mvnw test`) demandent aussi MongoDB. Pour remplir la recherche avec les produits existants : `POST /produits/republication` sur le Catalogue, avec un jeton administrateur.

### Ensemble de la plateforme

**À compléter** : commande Docker Compose, une fois les services et l'infrastructure prêts.

## Documentation

- Équipe :
  - [E1 : sujet et analyse fonctionnelle](Documentation/equipe/E1-sujet-et-analyse-fonctionnelle.docx)
  - [E2 : découpage en microservices](Documentation/equipe/E2-decoupage-en-microservices.docx)
  - [E3 et E4 : données, communication et architecture](Documentation/equipe/E3-E4-donnees-communication-architecture.docx)
- Diagrammes : [architecture](Documentation/Diagrams/architecture-globale-horizontale.png), [cas d'utilisation](Documentation/Diagrams/diagramme-cas-utilisation.png)
- Fiches de conception (données, API REST, interactions) :
  - [Catalogue](Documentation/catalogue/Catalogue-fiche-conception.docx)
  - [Service commun](Documentation/catalogue/Microservice-commun-fiche-conception.docx), élargi en [service intelligence](Documentation/fiches-microservices/Service-intelligence-fiche-conception.docx)
  - [Commandes](Documentation/fiches-microservices/Commandes-fiche.pdf), [Paiement](Documentation/fiches-microservices/Paiement-fiche.pdf), [Livraison](Documentation/fiches-microservices/Livraison-fiche.pdf), [Notifications](Documentation/fiches-microservices/Notifications-fiche.pdf), [Avis](Documentation/fiches-microservices/Avis-fiche.pdf)
- API REST et interactions de chaque service : [endpoints](Documentation/Diagrams/endpoints), [interactions](Documentation/Diagrams/interactions)
- [Présentation](Documentation/Presentation/Presentation-TuniCraft.pdf)

## Suivi des tâches

**À compléter** : lien vers l'outil de gestion de projet de l'équipe (Trello, Jira, GitHub Projects…).

## Communication synchrone (atelier 3, interaction I-1)

`commande-service` (port 8082, démonstration) appelle `catalogue-service` avec OpenFeign, par son nom Eureka :
`GET /produits/{id}` puis `PATCH /produits/{id}/stock` (`RESERVER`), avec le jeton de son compte de service Keycloak.

| Situation | Réponse de `commande-service` |
|---|---|
| Commande valide | 201 |
| Stock insuffisant | 409 |
| Produit inexistant ou retiré | 404 |
| Réponse du Catalogue illisible | 502 |
| Catalogue arrêté ou absent d'Eureka | 503 (la lecture du produit est réessayée une fois) |

Démarrage : MySQL, Keycloak, Eureka, `catalogue-service`, puis `commande-service`.
Tests : importer `Documentation/Postman/Atelier-OpenFeign.postman_collection.json` et lancer la collection dans l'ordre.

Relations avec les autres services (REST et événements) : `Documentation/catalogue/Contrat-integration-Catalogue.md`.
