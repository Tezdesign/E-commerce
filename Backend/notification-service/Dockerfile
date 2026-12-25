# Chapitre 9 : image Docker du service Notifications (build en 2 étapes)
#
#   docker build -t notification-service .
#   docker run -p 8085:8085 notification-service      (mode autonome : H2, sans RabbitMQ)

# ---------- Étape 1 : compilation avec Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Les dépendances sont téléchargées dans une couche à part : elles restent en cache
# tant que pom.xml ne change pas (reconstruction beaucoup plus rapide).
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Étape 2 : image d'exécution légère (JRE seulement, sans Maven ni sources) ----------
FROM eclipse-temurin:17-jre
WORKDIR /app

# Ne pas exécuter l'application en root
RUN groupadd --system spring && useradd --system --gid spring spring
COPY --from=build --chown=spring:spring /app/target/notification-service-*.jar app.jar
USER spring

EXPOSE 8085
# La JVM adapte sa mémoire aux limites du conteneur
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
