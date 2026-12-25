# Image Keycloak de TuniCraft : le realm tunicraft est importe au demarrage
# (utile sur KillerCoda, ou aucun fichier local n'est disponible)
FROM quay.io/keycloak/keycloak:26.3.1
COPY realm-tunicraft.json /opt/keycloak/data/import/realm-tunicraft.json
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
CMD ["start-dev", "--import-realm"]
