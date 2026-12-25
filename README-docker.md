# TuniCraft - deploiement Docker (microservice Paiement)

Equipe Digital Innovators - module AWD, ESPRIT 2026-2027. Responsable Paiement : Tasnim Tlili.

| Conteneur | Image | Port poste |
|---|---|---|
| mysql | `<user>/tunicraft-mysql:1.0` (MySQL 8 + paiement_db.sql) | 3307 |
| rabbitmq | `rabbitmq:3-management` | 5672, 15672 |
| keycloak | `<user>/tunicraft-keycloak:1.0` (Keycloak 26.3.1 + realm tunicraft) | 8080 |
| eureka-server | `<user>/tunicraft-eureka:1.0` | 8761 |
| commandes | `<user>/tunicraft-commandes-mock:1.0` (service Commandes simule) | 8086 |
| paiement | `<user>/tunicraft-paiement:1.0` | 8084 |
| gateway | `<user>/tunicraft-gateway:1.0` | 8085 |

## Lancer en local

1. Arreter ce qui occupe deja ces ports : RabbitMQ et Keycloak lances a la main, anciens conteneurs (`docker rm -f keycloak rabbitmq`).
   Le MySQL de XAMPP peut rester : le conteneur MySQL est expose sur 3307.
2. Mettre son nom Docker Hub dans `.env` (`DOCKERHUB_USER=...`).
3. `docker compose up --build` (premier build long : Maven telecharge les dependances).
4. Verifier : http://localhost:8761 (GATEWAY, PAIEMENT, COMMANDES), http://localhost:8085/swagger-ui.html

## Pousser sur Docker Hub

```bash
docker login
docker compose build
docker compose push mysql keycloak eureka-server commandes paiement gateway
```
(rabbitmq est une image officielle : on ne la pousse pas.)

## Lancer sur KillerCoda

Copier `docker-compose.killercoda.yml` (aucune ligne build), puis :

```bash
export DOCKERHUB_USER=votre-compte
docker compose -f docker-compose.killercoda.yml up -d
docker ps
```

Le realm Keycloak et les donnees MySQL sont integres aux images : aucun autre fichier n'est necessaire.
