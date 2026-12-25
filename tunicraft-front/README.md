# TuniCraft Paiement — interface Angular

Interface web du microservice Paiement (Angular 22, composants standalone, signals).

## Architecture

Le backend n'est pas modifie : pas de CORS ajoute, pas de nouveau client Keycloak.
Le serveur de developpement Angular relaie les appels (`proxy.conf.json`), donc le navigateur
ne parle qu'a http://localhost:4200 :

```
Navigateur -> http://localhost:4200
   /realms/**        -> Keycloak     :8080  (connexion, meme appel que Postman 0a)
   /paiements/**     -> API Gateway  :8085
   /factures/**      -> API Gateway  :8085
   /gateway-health   -> API Gateway  :8085/actuator/health
   /simulation/**    -> Paiement     :8084  (direct : retablir meme si DOWN dans Eureka)
   /paiement-health  -> Paiement     :8084/actuator/health
```

Chaque appel API porte `Authorization: Bearer <jeton>` (intercepteur) ; le jeton est renouvele
automatiquement avec le refresh_token avant ses 30 minutes.

Les pages Angular ont des adresses differentes de l'API (`/transactions`, `/facturation`,
`/admin/panne`) pour qu'un rechargement de page ne parte pas vers le backend.

## Ecrans

| Ecran | Client (cli-010, cli-011) | Admin (ahmed) |
| --- | --- | --- |
| Tableau de bord | ses paiements + sante des services | tous les paiements + sante |
| Payer une commande | client fixe (vient du jeton) | choisit le client |
| Paiements | ses paiements, filtres | tous, filtre par client |
| Detail d'un paiement | lecture, facture PDF | + formulaire de remboursement |
| Factures | ses factures, PDF | toutes, filtre par client |
| Simulation de panne | — (masque) | panne / retablir, sante en direct |

## Lancer

Prerequis : Node.js 20.19+ ou 22+, et le backend demarre (`docker compose up -d`).

```bash
npm install
npm start
```

Ouvrir http://localhost:4200, puis se connecter (les comptes sont cliquables sur la page) :

| Utilisateur | Mot de passe | Role |
| --- | --- | --- |
| ahmed | ahmed123 | ADMIN |
| cli-010 | cli010 | CLIENT |
| cli-011 | cli011 | CLIENT |

Ces comptes sont des comptes de developpement.

## Fichiers principaux

- `proxy.conf.json` : relais vers Keycloak, la Gateway et Paiement
- `src/app/pages/login.ts` : page de connexion
- `src/app/core/config.ts` : client Keycloak utilise (paiement-service, secret de developpement)
- `src/app/core/auth.ts` : connexion, roles lus dans le jeton, renouvellement, deconnexion
- `src/app/core/auth.interceptor.ts` : ajoute le jeton a chaque appel vers la Gateway
- `src/app/core/api.ts` : tous les appels REST + lecture des erreurs Problem Details
- `src/app/core/admin.guard.ts` : page de connexion si non connecte ; masque les pages admin (la vraie protection reste le 403 du serveur)
- `src/app/pages/*` : un fichier par ecran
