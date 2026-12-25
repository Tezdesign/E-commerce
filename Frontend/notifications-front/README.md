# Front Angular — Notifications (M5)

Interface web du microservice **Notifications** de la plateforme e-commerce des artisans tunisiens.
Angular 22 (composants standalone, signals), connexion **Keycloak** (OpenID Connect, Authorization Code + PKCE).

## Écrans

| Écran | Rôle | Appels au microservice |
|---|---|---|
| **Cloche** (bandeau) : badge des non lues + 5 dernières | tous | `GET /api/notifications/me/non-lues/count` (toutes les 10 s), `GET /api/notifications/me?size=5` |
| **Mes notifications** : filtres Toutes / Non lues / Lues, pagination, « Marquer lue », « Tout marquer comme lu » | tous | `GET /api/notifications/me`, `PATCH /{id}/lire`, `PATCH /me/lire-tout` |
| **Suivi** : recherche par statut / destinataire, relance des notifications en échec | admin | `GET /api/notifications`, `POST /{id}/relancer` |
| **Modèles** : modifier le texte avec aperçu, activer / désactiver, créer | admin | `GET/POST/PUT /api/modeles`, `PATCH /{id}/activation` |
| **Simulation** : publier un événement comme Commandes ou Livraison | admin | `POST /api/simulation/evenements` → RabbitMQ |

Le menu utilisateur (avatar) affiche l'identifiant Keycloak (`sub`) : c'est le `destinataireId`
à utiliser dans la simulation pour envoyer une notification à un autre compte.

## Démarrer

Prérequis : Node.js 22+, Keycloak (8080) avec le client `notification-front`
(`outils-microservices/configurer-keycloak-front.sh`), microservice Notifications (8085).
Pour la simulation via RabbitMQ, lancer le microservice avec RabbitMQ actif
(`spring.rabbitmq.listener.simple.auto-startup=true` ou profil `integration`) ;
sinon l'événement est traité directement.

```powershell
npm install
npm start
```

Ouvrir http://localhost:4200 : redirection vers la page de connexion Keycloak.

## Scénario de démonstration

1. Se connecter avec **admin1** → Simulation → type « Colis en route », destinataire = identifiant de **client1**
   (le copier depuis le menu utilisateur de client1) → Publier.
2. Dans une fenêtre privée, se connecter avec **client1** : la cloche affiche 1 en quelques secondes,
   la notification « Colis en route » apparaît dans la liste.
3. admin1 → Modèles → désactiver « Commande payée » → simuler un « Commande payée » →
   Suivi : la notification est en **ECHEC** → réactiver le modèle → **Relancer** → client1 la reçoit.

## Configuration

`src/app/config.ts` : adresse de l'API et de Keycloak. Derrière la Gateway de l'équipe,
remplacer `apiUrl` par l'adresse de la Gateway (ex. `http://localhost:8093`) : les chemins `/api/...` ne changent pas.

## Structure

```
src/app/
├── config.ts                 adresses API / Keycloak
├── core/
│   ├── auth.service.ts       utilisateur connecté, rôles, jeton
│   ├── auth.interceptor.ts   ajoute "Authorization: Bearer" aux appels API
│   ├── notification-api.service.ts   appels REST + messages d'erreur (Problem Details)
│   ├── etat.service.ts       compteur de la cloche (rafraîchi toutes les 10 s), toasts
│   └── models.ts             types identiques aux DTO du backend
├── shared/                   cloche, carte de notification, formatage des dates
└── pages/                    mes-notifications, admin-suivi, admin-modeles, admin-simulation
```

## Tests

```powershell
npx ng test --watch=false
```

Remarque Windows : si le dossier du projet a un chemin très long (> 260 caractères),
les tests peuvent échouer avec `ERR_PACKAGE_IMPORT_NOT_DEFINED` ; extraire le projet dans un dossier court (ex. `C:\projets`).
