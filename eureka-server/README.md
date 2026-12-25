# Eureka Server - TuniCraft

Annuaire des microservices TuniCraft (Spring Boot 4.1.2, Spring Cloud 2025.1.4).

## Lancer

1. `mvn spring-boot:run` (ou Run sur `EurekaServerApplication`).
2. Ouvrir le dashboard : http://localhost:8761
3. Registre brut (XML) : http://localhost:8761/eureka/apps

Ordre de demarrage : MySQL, puis ce serveur Eureka, puis les microservices.

## Configuration d'un microservice client

```properties
eureka.client.service-url.defaultZone=http://localhost:8761/eureka
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
```

Tous les microservices doivent utiliser la meme version de Spring Cloud (2025.1.4) et une version de
Spring Boot compatible (4.0.x ou 4.1.x).

Auto-preservation desactivee en local (`eureka.server.enable-self-preservation=false`) pour voir
disparaitre rapidement une instance arretee.
