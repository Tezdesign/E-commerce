# Gateway — ECommerce Artisans

Point d'entrée unique (port **8093**). Valide le jeton JWT Keycloak puis route vers les
microservices enregistrés dans Eureka (`lb://livraison`).
Ordre de démarrage : Keycloak → Eureka → Livraison → Gateway.
