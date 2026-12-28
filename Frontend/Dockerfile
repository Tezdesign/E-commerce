# Image Docker du front réuni : Angular est compilé, puis servi par nginx
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
# npm install et non npm ci : le package-lock créé sur Mac ne liste pas des paquets requis sous Linux
RUN npm install --no-audit --no-fund
COPY . .
RUN npx ng build

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/tunicraft-web/browser /usr/share/nginx/html
EXPOSE 80
