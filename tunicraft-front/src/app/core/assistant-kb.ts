/**
 * Base de connaissances de l'assistant local : le microservice Paiement de TuniCraft.
 * Chaque entree : mots-cles (sans accents, minuscules), reponse (mini markdown), liens d'action.
 */
export interface Action {
  libelle: string;
  lien: string;
  externe?: boolean;
}

export interface Connaissance {
  cles: string[];
  reponse: string;
  actions?: Action[];
}

export const CONNAISSANCES: Connaissance[] = [
  {
    cles: ['architecture', 'microservice', 'projet', 'tunicraft', 'fonctionne', 'schema', 'composant'],
    reponse: `**Architecture du microservice Paiement**
- Le navigateur (Angular) appelle l'**API Gateway** (port 8085), point d'entrée unique.
- La Gateway vérifie le **jeton Keycloak**, puis route \`lb://paiement\` via **Eureka** (8761).
- **Paiement** (8084) vérifie la commande auprès de **Commandes** avec **OpenFeign**, débite la passerelle, émet la facture et publie un événement **RabbitMQ**.
- Les données sont dans **MySQL** (\`paiement_db\`). Tout tourne dans **Docker Compose** (7 conteneurs).`,
  },
  {
    cles: ['eureka', 'decouverte', 'registry', 'enregistre', '8761'],
    reponse: `**Eureka** est l'annuaire des services. Paiement, Commandes et la Gateway s'y enregistrent par leur nom.
- La Gateway appelle \`lb://paiement\` sans connaître d'adresse IP.
- Avec \`eureka.client.healthcheck.enabled=true\`, Eureka reprend l'état d'**Actuator** : si Paiement passe DOWN, la Gateway ne lui envoie plus rien.`,
    actions: [{ libelle: 'Ouvrir Eureka', lien: 'http://localhost:8761', externe: true }],
  },
  {
    cles: ['gateway', 'passerelle api', '8085', 'route', 'routage', 'load balancing', 'loadbalancer'],
    reponse: `**API Gateway** (Spring Cloud Gateway 5, port 8085) :
- route \`/paiements/**\` et \`/factures/**\` vers \`lb://paiement\` (répartition de charge) ;
- vérifie le **JWT** avant de router (401 sans jeton) ;
- protège Paiement par un **circuit breaker** Resilience4j avec repli \`/fallback/paiement\` (503 propre) ;
- \`/actuator/gateway/routes\` liste les routes chargées.`,
    actions: [{ libelle: 'Swagger via la Gateway', lien: 'http://localhost:8085/swagger-ui.html', externe: true }],
  },
  {
    cles: ['circuit', 'breaker', 'resilience', 'fallback', 'repli'],
    reponse: `**Circuit breaker** (Resilience4j, nom \`paiementCB\`) :
- fenêtre de 4 appels, ouverture à 50 % d'échecs ;
- reste **OPEN** 15 s, puis laisse passer 2 appels de test (HALF_OPEN) ;
- pendant ce temps, la Gateway répond par le repli : **503 « Service Paiement temporairement indisponible »**.`,
  },
  {
    cles: ['keycloak', 'jwt', 'jeton', 'token', 'connexion', 'login', 'role', 'admin', 'securite', 'oauth'],
    reponse: `**Sécurité avec Keycloak** (realm \`tunicraft\`) :
- l'utilisateur obtient un **jeton JWT** (30 min) ;
- Paiement lit les rôles du client \`paiement-service\` : **CLIENT** (ses propres paiements) ou **ADMIN** (tout, remboursements, simulation) ;
- le \`clientId\` d'un CLIENT vient du jeton (\`cli-010\` → \`CLI-010\`), jamais du corps de la requête.`,
  },
  {
    cles: ['401', 'non authentifie', 'expire'],
    reponse: `**401 Non authentifié** : jeton absent, invalide ou **expiré** (30 min).
- Dans l'interface, le jeton est renouvelé automatiquement ; sinon reconnecte-toi.
- Dans Postman : renvoie la requête **0a**. Dans Swagger : Authorize → Logout → recolle le jeton.`,
  },
  {
    cles: ['403', 'interdit', 'acces refuse', 'forbidden'],
    reponse: `**403 Accès refusé** : le jeton est valide mais ne donne pas le droit.
- un CLIENT qui paie ou consulte pour un **autre client** ;
- un CLIENT qui tente un **remboursement** ou la **simulation** (réservés à ADMIN).`,
  },
  {
    cles: ['404', 'introuvable', 'not found'],
    reponse: `**404 Introuvable** : la ressource n'existe pas (paiement, facture) ou la **commande** est inconnue du service Commandes (réponse transmise par OpenFeign).`,
  },
  {
    cles: ['409', 'conflit', 'deja payee', 'deja paye'],
    reponse: `**409 Conflit** (règle métier) :
- la commande est **déjà payée** ;
- la commande n'est pas au statut \`EN_ATTENTE_PAIEMENT\` (ex. annulée) ;
- un remboursement dépasse le **reste remboursable**.`,
  },
  {
    cles: ['502', 'bad gateway', 'cmd-bad'],
    reponse: `**502** : le service **Commandes** a répondu, mais de façon invalide (JSON malformé). OpenFeign lève une \`DecodeException\`, que Paiement traduit en 502. La commande de test \`CMD-BAD\` le provoque.`,
  },
  {
    cles: ['503', 'indisponible', 'unavailable'],
    reponse: `**503 Service indisponible** :
- la **passerelle de paiement** est en panne (simulation) ;
- ou le service **Commandes** ne répond pas (\`RetryableException\` d'OpenFeign) ;
- ou, côté Gateway, Paiement est DOWN ou arrêté : c'est le **repli du circuit breaker**.
Dans tous les cas, **rien n'est débité**.`,
  },
  {
    cles: ['rabbitmq', 'rabbit', 'asynchrone', 'evenement', 'message', 'queue', 'file', 'annulee', 'amqp'],
    reponse: `**RabbitMQ** (communication asynchrone) :
- après chaque paiement, Paiement publie \`PaiementConfirme\` dans **paiementQueue**, **après le commit** (jamais pour un paiement annulé par rollback) ;
- il écoute **commandeAnnuleeQueue** : un message \`CMD-xxxx\` déclenche le **remboursement automatique** ;
- le consommateur est **idempotent** : un second message ne rembourse pas deux fois.`,
    actions: [{ libelle: 'Console RabbitMQ', lien: 'http://localhost:15672', externe: true }],
  },
  {
    cles: ['openfeign', 'feign', 'commandes', 'synchrone', 'verification'],
    reponse: `**OpenFeign** (communication synchrone) : avant de débiter, Paiement appelle \`GET /commandes/{id}\` sur le service **Commandes** (trouvé via Eureka).
- il vérifie le **client**, le **montant** et le statut \`EN_ATTENTE_PAIEMENT\` ;
- le jeton de l'utilisateur est **relayé** ;
- un \`ErrorDecoder\` traduit les erreurs : 404, 403, 409, 502, 503.`,
  },
  {
    cles: ['idempotence', 'idempotency', 'double', 'deux fois', 'cle'],
    reponse: `**Idempotence** : chaque \`POST /paiements\` porte l'en-tête **Idempotency-Key**, avec une contrainte UNIQUE en base.
- même clé renvoyée → **200** et la **même transaction** : aucun double débit ;
- nouvelle clé → **201** et une nouvelle transaction.
Dans « Payer une commande », la clé est affichée et peut être régénérée.`,
    actions: [{ libelle: 'Payer une commande', lien: '/payer' }],
  },
  {
    cles: ['actuator', 'sante', 'health', 'metrique', 'metrics', 'supervision'],
    reponse: `**Actuator** :
- \`/actuator/health\` : état global + composants (\`db\`, \`passerelle\` avec un **HealthIndicator** personnalisé, \`discoveryComposite\`…) ;
- \`/actuator/metrics/http.server.requests\` : nombre et durée des requêtes par code HTTP ;
- un seul composant DOWN met tout le service **DOWN**, et Eureka le voit.`,
  },
  {
    cles: ['panne', 'simulation', 'simuler', 'retablir'],
    reponse: `**Simulation de panne** (ADMIN) :
1. « Provoquer une panne » → \`passerelle\` DOWN → Paiement DOWN ;
2. environ 30 s plus tard, Eureka affiche PAIEMENT DOWN ;
3. la Gateway répond 503 ;
4. « Rétablir » → tout repasse UP.`,
    actions: [{ libelle: 'Ouvrir la simulation', lien: '/admin/panne' }],
  },
  {
    cles: ['docker', 'compose', 'conteneur', 'image', 'docker hub', 'killercoda'],
    reponse: `**Docker** : 7 conteneurs avec \`docker compose up -d\` (mysql, rabbitmq, keycloak, eureka, commandes, paiement, gateway).
- Dockerfiles **multi-étapes** : Maven compile, seule une image JRE est gardée ;
- images publiées sur Docker Hub (\`tass2003/tunicraft-…\`) ;
- \`docker-compose.killercoda.yml\` lance tout sans compiler.`,
  },
  {
    cles: ['facture', 'tva', 'ht', 'ttc', 'pdf'],
    reponse: `**Facturation** : une facture est émise à chaque paiement accepté.
- **TVA 19 %** : HT = TTC / 1,19 ;
- numérotation \`FAC-année-000001\` ;
- PDF mis en page depuis la page Factures (bouton **PDF**), ou PDF brut du serveur (bouton **Serveur**).`,
    actions: [{ libelle: 'Voir les factures', lien: '/facturation' }],
  },
  {
    cles: ['rembourse', 'remboursement', 'rembourser', 'refund'],
    reponse: `**Remboursements** (ADMIN) : \`POST /paiements/{id}/remboursements\` avec un montant et un motif.
- partiel → statut **REMBOURSEE_PARTIELLEMENT** ; total → **REMBOURSEE** ;
- impossible au-delà du reste remboursable (409).
Dans l'interface : ouvre une transaction, puis « Effectuer un remboursement ».`,
    actions: [{ libelle: 'Voir les transactions', lien: '/transactions' }],
  },
  {
    cles: ['statut', 'statuts', 'etat', 'reussie', 'refusee', 'attente', 'virement', '5000'],
    reponse: `**Statuts d'une transaction** :
- **REUSSIE** : débit accepté ;
- **REFUSEE** : refus de la passerelle (montant > 5000 TND) ;
- **EN_ATTENTE** : virement, confirmé plus tard par le **webhook** ;
- **REMBOURSEE_PARTIELLEMENT** / **REMBOURSEE**.`,
  },
  {
    cles: ['erreur', 'problem', 'rfc', '400', 'validation'],
    reponse: `Toutes les erreurs suivent la norme **RFC 9457** (\`application/problem+json\`) avec \`title\`, \`status\` et \`detail\`.
- **400** : validation (montant négatif, champ manquant, \`size\` hors de 1 à 100) ;
- 401, 403, 404, 409, 502, 503 : demande-moi le détail de chaque code.`,
  },
  {
    cles: ['tester', 'test', 'postman', 'swagger', 'demo', 'validation', 'presenter'],
    reponse: `**Tester le microservice** :
- **Postman** : collection « Atelier API Gateway » → Run, 20/20 tests ;
- **Swagger** : http://localhost:8085/swagger-ui.html → Authorize avec le jeton ;
- **Démo** : connexion, paiement (201), même clé (200), erreurs, RabbitMQ, simulation de panne.`,
    actions: [{ libelle: 'Swagger', lien: 'http://localhost:8085/swagger-ui.html', externe: true }],
  },
  {
    cles: ['port', 'ports', 'adresse', 'url', 'lien'],
    reponse: `**Adresses utiles** :
- Interface : http://localhost:4200
- Gateway + Swagger : http://localhost:8085/swagger-ui.html
- Paiement : 8084 · Commandes : 8086
- Eureka : http://localhost:8761 · Keycloak : http://localhost:8080
- RabbitMQ : http://localhost:15672 (guest / guest) · MySQL : 3307`,
  },
  {
    cles: ['commande test', 'cmd-test', 'exemple', 'donnees de test'],
    reponse: `**Commandes de test** (service Commandes simulé) :
- \`CMD-TEST-…\` : toujours payable, client **CLI-010**, 119,000 TND ;
- \`CMD-1001\` (CLI-010, 119), \`CMD-1002\` (CLI-010, 250), \`CMD-1003\` (CLI-011, 75,500) ;
- \`CMD-0001\`/\`0002\` déjà payées (409), \`CMD-0005\` annulée, \`CMD-BAD\` → 502.`,
    actions: [{ libelle: 'Payer CMD-TEST', lien: '/payer?commandeId=CMD-TEST-500&montant=119' }],
  },
];

export const SUGGESTIONS = [
  'Résume mes paiements',
  'Dernier paiement',
  'État des services',
  'Explique l\'idempotence',
  'Que veut dire 409 ?',
  'Comment marche RabbitMQ ?',
];
