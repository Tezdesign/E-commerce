FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/browser /usr/share/nginx/html
# Écrit l'URL publique de Keycloak au démarrage du conteneur
RUN printf '#!/bin/sh\necho "window.KEYCLOAK_URL=\\"$KEYCLOAK_URL\\";" > /usr/share/nginx/html/config.js\n' > /docker-entrypoint.d/40-config.sh && chmod +x /docker-entrypoint.d/40-config.sh
EXPOSE 80
