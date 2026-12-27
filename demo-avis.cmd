@echo off
rem Lance le microservice Avis et son front en mode demo : Java 17+ et Node.js 22+ suffisent.
rem Ni Docker, ni MySQL, ni RabbitMQ, ni Keycloak. Donnees fictives, en memoire.
setlocal
set "RACINE=%~dp0"

where java >nul 2>nul || (echo Java 17 ou plus est necessaire : https://adoptium.net & pause & exit /b 1)
where npm >nul 2>nul || (echo Node.js 22 ou plus est necessaire : https://nodejs.org & pause & exit /b 1)

echo [1/3] Demarrage du backend dans une autre fenetre (http://localhost:8088)...
start "avis-service (demo)" /D "%RACINE%Backend\avis-service" cmd /k mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=demo

cd /d "%RACINE%Frontend\avis-front"
if not exist node_modules (
  echo [2/3] Installation du front, une seule fois...
  call npm ci || (echo Installation impossible, voir le message ci-dessus. & pause & exit /b 1)
)

echo [3/3] Attente du backend. Le premier lancement telecharge les bibliotheques Maven...
:attente
curl -sf http://localhost:8088/actuator/health >nul 2>nul && goto pret
ping -n 3 127.0.0.1 >nul
goto attente

:pret
echo Ouverture de http://localhost:4200 - fermer les deux fenetres pour tout arreter.
call npm run demo
