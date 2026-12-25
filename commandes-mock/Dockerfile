# ---------- Etape 1 : construire le .jar avec Maven (pas besoin de "mvn install" sur le poste)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
# Telecharge les dependances une seule fois (couche mise en cache tant que pom.xml ne change pas)
RUN mvn -q -B dependency:go-offline
COPY src ./src
# -DskipTests : les tests demandent une base et un Keycloak qui ne tournent pas pendant le build
RUN mvn -q -B clean package -DskipTests

# ---------- Etape 2 : image d'execution legere (JRE seulement, sans Maven ni sources)
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Commandes (simule) ecoute sur le port 8086
EXPOSE 8086
ENTRYPOINT ["java", "-jar", "app.jar"]
