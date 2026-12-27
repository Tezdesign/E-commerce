# Front Angular — Avis (M6)

Interface web du microservice **Avis** de la plateforme e-commerce des artisans tunisiens.
Angular 22 (composants standalone, signals), connexion **Keycloak** (OpenID Connect, Authorization Code + PKCE).

## Écrans

| Écran | Accès | Appels au microservice |
|---|---|---|
| **Produits** : note moyenne et nombre d'avis | public | `GET /api/produits/notes` |
| **Avis d'un produit** : répartition, filtre par note, tri, formulaire, signalement | public, publication pour le client | `GET /api/produits/{id}/note`, `GET /api/avis`, `POST /api/avis`, `POST /api/avis/{id}/signalements` |
| **Mes avis** : modifier, supprimer, voir le statut | client | `GET /api/avis/me`, `PUT` et `DELETE /api/avis/{id}` |
| **Ma réputation** : note de l'artisan, derniers avis reçus | artisan | `GET /api/artisans/{id}/note`, `GET /api/avis?artisanId=` |
| **Modération** : republier, masquer, supprimer, lire les signalements | admin | `GET /api/avis/moderation`, `PATCH /api/avis/{id}/statut` |
| **Simulation** : livrer un produit, panne de Commandes, publier un produit, événements | admin | `/api/simulation` |

![Avis d'un produit](../../Documentation/captures-avis/fiche-produit.jpg)
![Modération](../../Documentation/captures-avis/moderation.jpg)

## Démarrer

**Mode démo** (sans Docker ni Keycloak) : double-clic sur `demo-avis.cmd` à la racine du dépôt.
À la main, avec le backend déjà lancé en profil `demo` :

```powershell
npm ci
npm run demo
```

**Mode complet** : `docker compose up -d --build` dans `Backend` (front compris, http://localhost:4200).
Pour développer le front : `docker compose stop front`, puis `npm ci` et `npm start`.

> Sous Windows, cloner le dépôt dans un dossier court (`C:\projets\E-commerce`) : `node_modules`
> contient des chemins longs qui dépassent parfois la limite de Windows.

## Scénario de démonstration

1. Sans se connecter : ouvrir un produit, filtrer par note, trier.
2. **client** → « Vase peint à la main de Sejnane » → 5 étoiles, commentaire → Publier : la moyenne change.
3. Toujours **client** → « Fouta en coton tissée » → Publier : refusé, ce produit n'a pas été reçu.
4. **client** → signaler l'avis publicitaire de « Promo X. » sur le vase : c'est le 3ᵉ signalement, l'avis disparaît.
5. **admin** → Modération → lire les signalements → Masquer.
6. **admin** → Simulation → livrer la fouta à `client` : l'avis refusé à l'étape 3 est maintenant accepté.
7. **admin** → Simulation → panne de Commandes : publier un avis affiche un message clair et garde le texte saisi.
8. **artisan** → Ma réputation : la note et les avis reçus.

## Configuration

- `src/app/config.ts` : Gateway (8085) et Keycloak (8089, realm `tunicraft`).
- `src/app/config.demo.ts` : remplace le précédent avec `npm run demo` (appel direct du service, 8088).

## Structure

```
src/app/
├── config.ts, config.demo.ts   adresses API / Keycloak
├── core/
│   ├── auth.service.ts          utilisateur connecté, rôles
│   ├── keycloak-auth, demo-auth les deux façons de se connecter
│   ├── auth.interceptor.ts      ajoute "Authorization: Bearer" aux appels API
│   ├── avis-api.service.ts      appels REST + messages d'erreur (Problem Details)
│   └── models.ts                types identiques aux DTO du backend
├── shared/                      étoiles, carte d'avis, formulaires, pagination, formats
└── pages/                       un fichier par écran
```

## Tests

```powershell
npm test
```
