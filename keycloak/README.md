# Keycloak - realm tunicraft (developpement)

Lancer Keycloak (port 8080) en important le realm :

```bash
docker run --name keycloak -p 8080:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v "$(pwd):/opt/keycloak/data/import" \
  quay.io/keycloak/keycloak:latest start-dev --import-realm
```
(Windows PowerShell : remplacer `$(pwd)` par `${PWD}`.)

Sans Docker : console http://localhost:8080 > Manage realms > Create realm > Resource file > `realm-tunicraft.json`.

| Element | Valeur |
|---|---|
| Realm | `tunicraft` |
| Client du microservice | `paiement-service` (secret `paiement-secret-dev`), roles `CLIENT`, `ADMIN` |
| Client de la Gateway | `gateway` (secret `gateway-secret-dev`), compte de service avec `ADMIN` |
| Utilisateurs | `ahmed` / `ahmed123` (ADMIN), `cli-010` / `cli010` (CLIENT), `cli-011` / `cli011` (CLIENT) |
| Endpoint de jeton | http://localhost:8080/realms/tunicraft/protocol/openid-connect/token |

ATTENTION : secrets et mots de passe de DEVELOPPEMENT uniquement. Ne jamais les reutiliser ailleurs.
