# Image MySQL de TuniCraft : la base paiement_db et ses donnees d'exemple sont creees
# automatiquement au premier demarrage (scripts de /docker-entrypoint-initdb.d)
FROM mysql:8.0
COPY database/paiement_db.sql /docker-entrypoint-initdb.d/01-paiement_db.sql
