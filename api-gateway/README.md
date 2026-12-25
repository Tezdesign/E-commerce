# API Gateway - TuniCraft

Point d'entree unique des microservices (Spring Boot 4.1.2, Spring Cloud 2025.1.4, Gateway 5.x WebFlux).

## Lancer

Ordre : MySQL, `eureka-server` (8761), `paiement` (8084), puis cette Gateway (8085).

- Paiement via la Gateway : http://localhost:8085/paiements
- Portail Swagger unifie : http://localhost:8085/swagger-ui.html
- Routes actives : http://localhost:8085/actuator/gateway/routes

## Gateway 5.x : ce qui change par rapport a l'atelier

| Atelier (Gateway 4.x) | Ce projet (Gateway 5.x) |
|---|---|
| `spring-cloud-starter-gateway` | `spring-cloud-starter-gateway-server-webflux` |
| `spring.cloud.gateway.routes[0]...` | `spring.cloud.gateway.server.webflux.routes[0]...` |
| `@EnableEurekaClient` | `@EnableDiscoveryClient` (l'autre n'existe plus) |
| springdoc 2.5.0 webmvc | `springdoc-openapi-starter-webflux-ui` 3.1.0 (la Gateway est en WebFlux) |

## Profils

| Profil (VM option) | Effet |
|---|---|
| aucun | Routes dynamiques du fichier de proprietes (`lb://paiement`), Round Robin |
| `-Dspring.profiles.active=statique` | Route Java vers `http://localhost:8084`, sans Eureka (Partie 2) |
| `-Dspring.profiles.active=dynamique-java` | Route Java vers `lb://paiement` (Partie 3, Methode 1) |
| `-Dspring.profiles.active=random` | Load balancing Random applique uniquement a `paiement` (question 3) |

Chaque requete routee affiche dans la console :
`[GATEWAY] GET /paiements -> route PAIEMENT -> instance 192.168.x.x:8084`

## Postman

Collection a importer : `postman/Atelier_API_Gateway_Paiement.postman_collection.json` (variable `gateway` = http://localhost:8085).
