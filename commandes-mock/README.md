# commandes-mock - service Commandes SIMULE

Sert uniquement a tester l'appel OpenFeign **Paiement -> Commandes** avant l'integration avec le vrai
microservice Commandes. Nom Eureka : `COMMANDES`, port 8086, donnees en memoire.

| Requete | Effet |
|---|---|
| `GET /commandes/{id}` | Une commande : `{ "id", "clientId", "montantTotal", "statut" }` ; 404 si inconnue |
| `GET /commandes` | Toutes les commandes |
| `PATCH /commandes/{id}/statut?statut=PAYEE` | Change le statut |
| `GET /commandes/CMD-BAD` | JSON illisible (test 502 cote Paiement) |
| `GET /commandes/CMD-TEST-xxx` | Toujours EN_ATTENTE_PAIEMENT, 119.000 TND, CLI-010 |

Deuxieme instance (bonus round robin) : VM option `-Dserver.port=8096`.

A ne pas deployer : a l'integration, le vrai service Commandes doit exposer le meme endpoint
(ou CommandeClient / CommandeDto du Paiement doivent etre adaptes au sien).
