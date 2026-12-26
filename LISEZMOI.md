# Atelier Docker Compose — E-commerce Artisans

## 1. Préparer
- Démarrer Docker Desktop ; arrêter Keycloak, RabbitMQ et les services lancés depuis Eclipse.
- `.env` : remplacer `monuser` par votre identifiant Docker Hub.
- Exporter le realm (Keycloak local arrêté), depuis son dossier `bin` :
  `kc.bat export --realm JobBoardKeycloack --file JobBoardKeycloack-export.json`
  puis copier le fichier dans `realm/`.
- Le realm doit contenir le client public `angular-app` (redirect URI `http://localhost:4200/*`,
  web origin `http://localhost:4200`), les rôles `admin`/`user` et vos utilisateurs.

## 2. Lancer
    docker compose up -d --build
    docker compose ps
    docker compose logs -f livraison

| Service | URL |
|---|---|
| Front | http://localhost:4200 |
| Eureka | http://localhost:8761 |
| Gateway | http://localhost:8093/api/livraisons (jeton requis, sinon 401) |
| Keycloak | http://localhost:8080 (admin/admin) |
| RabbitMQ | http://localhost:15672 (guest/guest) |

## 3. Pousser sur Docker Hub
    docker login
    docker compose build
    docker compose push eureka livraison gateway front

## 4. KillerCoda (playground Ubuntu)
1. Coller `docker-compose.hub.yml` dans un fichier `docker-compose.yml`.
2. `mkdir realm` et y placer l'export (ou l'importer via la console Keycloak).
3. Menu Traffic/Ports, port 8080 : copier l'URL publique obtenue (sans `/` final).
4. `export DOCKERHUB_USER=...` et `export PUBLIC_KEYCLOAK_URL=https://...`, puis `docker compose up -d`.
5. Dans le client `angular-app`, ajouter l'URL publique du port 4200 (redirect URI avec `/*`, et web origin).
