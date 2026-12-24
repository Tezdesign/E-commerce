FROM eclipse-temurin:17
EXPOSE 8087
ADD target/commun-service-0.0.1-SNAPSHOT.jar commun.jar
ENTRYPOINT ["java", "-jar", "commun.jar"]
