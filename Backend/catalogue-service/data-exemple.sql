-- Donnees d'exemple pour cataloguedb (relancable sans creer de doublons)
SET NAMES utf8mb4;
USE cataloguedb;

-- "sub" Keycloak de l'utilisateur "artisan". Il change si le realm est reimporte.
SET @artisan = 'e4838bbb-0457-48f8-8571-d65679e29885';

START TRANSACTION;

INSERT IGNORE INTO categorie (nom, description) VALUES
  ('Poterie', 'Poterie artisanale de Nabeul'),
  ('Tapis', 'Tapis tissés à la main de Kairouan'),
  ('Cuivre', 'Cuivre martelé de la médina de Tunis'),
  ('Bois d''olivier', 'Ustensiles et décoration de Sfax');

DROP TEMPORARY TABLE IF EXISTS demo;
CREATE TEMPORARY TABLE demo (
  categorie VARCHAR(100), nom VARCHAR(150), description VARCHAR(2000),
  prix DECIMAL(10,3), quantite INT, seuil INT
) DEFAULT CHARSET=utf8mb4;

INSERT INTO demo VALUES
  ('Poterie', 'Assiette peinte', 'Assiette en céramique décorée à la main', 25.500, 20, 5),
  ('Poterie', 'Jarre en terre cuite', 'Jarre décorative de 40 cm', 68.000, 8, 2),
  ('Tapis', 'Tapis margoum', 'Margoum en laine, 120 x 180 cm', 340.000, 4, 1),
  ('Cuivre', 'Plateau ciselé', 'Plateau rond en cuivre, 45 cm', 115.000, 10, 3),
  ('Bois d''olivier', 'Mortier en olivier', 'Mortier et pilon', 32.900, 15, 4),
  ('Bois d''olivier', 'Planche à découper', 'Planche en olivier massif', 45.000, 0, 3);

INSERT INTO produit (nom, description, prix, categorie_id, artisan_id, statut, date_creation, date_modification)
SELECT d.nom, d.description, d.prix, c.id, @artisan, 'ACTIF', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM demo d
JOIN categorie c ON c.nom = d.categorie
WHERE NOT EXISTS (SELECT 1 FROM produit p WHERE p.nom = d.nom);

INSERT IGNORE INTO stock (produit_id, quantite_disponible, seuil_alerte, version)
SELECT p.id, d.quantite, d.seuil, 0
FROM demo d
JOIN produit p ON p.nom = d.nom;

DROP TEMPORARY TABLE demo;
COMMIT;
