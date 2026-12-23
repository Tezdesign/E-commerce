---
title: "Workshop n°1 : Explorer et tester l'API REST du BackEnd JobBoard"
subtitle: "AWD, année universitaire 2026-2027. Fiche complétée"
---

> Les réponses ci-dessous viennent d'une exécution réelle du backend fourni (code non modifié, base MySQL de test créée par le script `awd_db.sql`). Les 3 captures d'écran sont à insérer à la main (voir la fin du document).

# I. Démarrer le backend

**Q1. Port d'écoute.** L'application écoute sur le port **8080** (`server.port=8080` dans `application.properties`). La console le confirme avec la ligne :

`Tomcat started on port 8080 (http) with context path '/'`

**Q2. Définition 0-all.** La spécification brute se trouve à l'URL `http://localhost:8080/v3/api-docs/0-all`. Elle est au format **JSON** et utilise **OpenAPI 3.1.0**.

# II. Lire le contrat avant de cliquer

**Q3. Ressources et opérations.** L'API expose **5 ressources** et **31 opérations** :

| Ressource (tag) | Opérations |
|---|---|
| Candidates | 7 |
| Categories | 6 |
| Jobs | 6 |
| Candidatures (applications) | 7 |
| Addresses | 5 |

**Q4. Sous-ressources.**

| URI | Ce qu'elle représente |
|---|---|
| `/api/categories/{id}/jobs` | les offres d'une catégorie |
| `/api/jobs/{jobId}/applications` | les candidatures reçues par une offre |
| `/api/candidates/{candidateId}/applications` | les candidatures d'un candidat |
| `/api/candidates/{id}/address` (DELETE) | l'adresse d'un candidat : on la détache |
| `/api/candidates/{id}/address/{addressId}` (PUT) | l'association d'une adresse existante à un candidat |
| `/api/jobs/{id}/availability` (PATCH) | l'état « disponible » d'une offre |

**Q5. POST /api/applications.** Codes documentés :

| Code | Signification documentée |
|---|---|
| 201 | Candidature créée |
| 400 | Données invalides |
| 404 | Candidat ou offre introuvable |
| 409 | Offre non disponible, ou candidat ayant déjà postulé |

Dans le schéma `ApplicationRequest`, les champs obligatoires sont **`candidateId`** et **`jobId`**. `motivation` (2000 caractères maximum) et `applicationDate` sont facultatifs.

# III. Scénario nominal : le parcours d'une candidature

| # | Étape | Méthode et URI | Code | Observation |
|---|---|---|---|---|
| 1 | Lister les offres disponibles de la catégorie 1 | `GET /api/jobs?categoryId=1&available=true` | 200 | Tableau de 2 offres (Angular Developer, Java Spring Boot Developer). Pas d'en-tête `Location` |
| 2 | Créer mon candidat | `POST /api/candidates` | 201 | `Location: http://localhost:8080/api/candidates/5`. Le corps contient le candidat créé, avec son `id` et son adresse |
| 3 | Postuler à l'offre 2 | `POST /api/applications` | 201 | `Location: http://localhost:8080/api/applications/6`. `applicationDate` vaut la date du jour alors que je ne l'ai pas envoyée |
| 4 | Lister les candidatures de mon candidat | `GET /api/candidates/5/applications` | 200 | Tableau d'une candidature (id 6) |
| 5 | Modifier la motivation | `PUT /api/applications/6` | 200 | Corps renvoyé avec la nouvelle motivation |
| 6 | Retirer ma candidature | `DELETE /api/applications/6` | 204 | Aucun corps |
| 7 | Renvoyer exactement la même requête | `DELETE /api/applications/6` | 404 | Problem Details : « Application with id 6 not found » |

**Q6. Étapes 1 et 2.** L'étape 1 (GET) renvoie **200** sans `Location` et un tableau JSON. L'étape 2 (POST) renvoie **201 Created**, un `Location` et le candidat créé. L'en-tête `Location` contient l'**URI de la nouvelle ressource**. Le client peut ainsi la relire (`GET`) sans reconstruire l'URL lui-même.

**Q7. applicationDate.** Le serveur a enregistré la **date du jour** (2026-12-17). Ce comportement est annoncé dans Swagger UI, dans le schéma `ApplicationRequest`, sur le champ `applicationDate` : « Application date (yyyy-MM-dd). Defaults to today. »

**Q8. DELETE est-il idempotent ?** Oui. L'idempotence porte sur **l'état du serveur** après la requête, pas sur le code de réponse. Après un ou plusieurs `DELETE` identiques, le résultat est le même : la candidature n'existe plus. Le premier appel la supprime (204). Les suivants constatent son absence (404), sans autre effet de bord.

# IV. La chasse aux codes d'erreur

| # | Situation | Requête envoyée | Code | title / detail |
|---|---|---|---|---|
| E1 | E-mail invalide | `POST /api/candidates` avec `"email":"pas-un-email"` | 400 | « Validation failed » / « One or more fields are invalid », plus `errors.email` : « email must be a valid email address » |
| E2 | JSON mal formé | `POST /api/candidates` avec un corps tronqué (virgule finale, pas d'accolade fermante) | 400 | « Malformed request » / « Request body is missing or is not valid JSON » |
| E3 | Identifiant non numérique | `GET /api/jobs/abc` | 400 | « Invalid parameter » / « Parameter 'id' has an invalid value: abc » |
| E4 | Date de candidature dans le futur | `POST /api/applications` avec `"applicationDate":"2030-01-01"` | 400 | « Validation failed » / `errors.applicationDate` : « applicationDate cannot be in the future » |
| E5 | Offre inexistante | `GET /api/jobs/999` | 404 | « Resource not found » / « Job with id 999 not found » |
| E6 | Postuler à l'offre 4 (Data Engineer) | `POST /api/applications` avec `jobId=4` | 409 | « Conflict » / « Job 4 is not available anymore » |
| E7 | Postuler deux fois à la même offre | 2e `POST /api/applications` identique | 409 | « Conflict » / « Candidate 5 already applied to job 2 » |
| E8 | E-mail déjà utilisé | `POST /api/candidates` avec `amine.bensalah@example.com` | 409 | « Conflict » / « A candidate with email amine.bensalah@example.com already exists » |
| E9 | Supprimer l'offre 1 | `DELETE /api/jobs/1` | 409 | « Conflict » / « Job 1 has applications; delete them first » |
| E10 | Supprimer la catégorie 1 | `DELETE /api/categories/1` | 409 | « Conflict » / « Category 1 still has jobs; delete or move them first » |

**Q9. Format des erreurs.** Le `Content-Type` est **`application/problem+json`** (RFC 7807, Problem Details). Les champs communs à toutes les réponses sont `type`, `title`, `status`, `detail` et `instance`. En E1 apparaît en plus le champ **`errors`**, une table « champ → message ». Il indique au client **quels champs** sont invalides et pourquoi.

**Q10. E1 et E2.** Les deux renvoient 400, mais l'échec n'a pas lieu au même endroit. En E2, le corps n'est **pas du JSON valide** : le serveur ne peut même pas le lire (`HttpMessageNotReadableException`), l'erreur est **syntaxique**. En E1, le JSON est correct et se désérialise, mais une **règle de validation** (`@Email`) échoue (`MethodArgumentNotValidException`) : l'erreur est **sémantique**.

**Q11. Pourquoi 409 et pas 400 ?** Un 400 dit que la **requête elle-même** est incorrecte (syntaxe ou valeurs invalides). En E6, E7, E9 et E10, la requête est valide, mais elle **entre en conflit avec l'état actuel** des ressources : offre fermée, candidature déjà existante, offre ou catégorie encore référencée. Le client pourrait réussir plus tard si l'état changeait. C'est le sens du 409 Conflict.

**Q12. Pas de trace Java ni de message SQL.** Ces détails révèlent la technologie, les noms de tables et de classes, et les versions utilisées. Un attaquant s'en sert pour préparer son attaque (information leakage). Les réponses doivent aussi rester stables et lisibles par n'importe quel client. Les détails techniques restent dans les logs du serveur.

# V. Synthèse

**Observation HTTP → SQL (requête `POST /api/applications`).** Le serveur affiche ses requêtes SQL (`spring.jpa.show-sql=true`). Pour une seule requête HTTP, on observe dans l'ordre :

1. `select … from candidate where id=?` : le candidat existe-t-il ?
2. `select … from job where id=?` : l'offre existe-t-elle ?
3. `select a.id from application a join candidate … join job … where candidate=? and job=?` : le candidat a-t-il déjà postulé ?
4. `insert into application (application_date, candidate_id, job_id, motivation) values (?,?,?,?)`
5. des `select` pour construire la réponse (catégorie, candidat).

Les erreurs 404 et 409 sont donc détectées **avant** l'`insert`, par des `select` de vérification.

**Q13. Trois informations que Swagger UI donne et qu'une collection Postman ne donne pas forcément.**

1. Les **codes de réponse documentés** pour chaque opération, avec leur signification (201, 400, 404, 409).
2. Les **schémas** : champs obligatoires, types, contraintes (`maxLength`), exemples et valeurs par défaut (« Defaults to today »).
3. La **liste complète des ressources et des opérations** (31 opérations, 5 groupes, définitions par module), sous forme de contrat lisible par les machines (OpenAPI).

> Le PDF fourni s'arrête à la question Q13. Les questions Q14 à Q21 citées dans le barème ne figurent pas dans l'énoncé que j'ai reçu, donc elles ne sont pas traitées ici.

# Captures à insérer

1. **Capture 1 :** le backend lancé, avec Swagger UI ouvert sur `http://localhost:8080/swagger-ui.html` (et la ligne `Tomcat started on port 8080` de la console).
2. **Capture 2 :** la réponse de l'étape 3, avec le code 201 et l'en-tête `Location` visibles.
3. **Capture 3 :** une réponse 409 au format Problem Details (par exemple E7 ou E9).
