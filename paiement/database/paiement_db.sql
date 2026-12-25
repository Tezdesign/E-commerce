-- =====================================================================
-- TuniCraft - Microservice Paiement
-- Base propre au service (aucune table partagee avec les autres services)
-- Execution : mysql -u root -p < database/paiement_db.sql
-- (ou import dans phpMyAdmin / MySQL Workbench)
-- =====================================================================

DROP DATABASE IF EXISTS paiement_db;
CREATE DATABASE paiement_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE paiement_db;

-- ---------------------------------------------------------------------
-- Transactions : entite centrale
-- commande_id et client_id sont de simples identifiants (pas de cle etrangere
-- vers les bases des services Commandes ou Clients)
-- ---------------------------------------------------------------------
CREATE TABLE transactions (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    commande_id       VARCHAR(50)    NOT NULL,
    client_id         VARCHAR(50)    NOT NULL,
    montant           DECIMAL(12, 3) NOT NULL,
    devise            VARCHAR(3)     NOT NULL DEFAULT 'TND',
    methode           VARCHAR(20)    NOT NULL,
    statut            VARCHAR(30)    NOT NULL,
    reference_externe VARCHAR(50),
    cle_idempotence   VARCHAR(100)   NOT NULL,
    date_creation     DATETIME(6)    NOT NULL,
    CONSTRAINT uk_transaction_cle_idempotence UNIQUE (cle_idempotence),
    CONSTRAINT ck_transaction_montant CHECK (montant > 0)
) ENGINE = InnoDB;

CREATE INDEX idx_transaction_commande ON transactions (commande_id);
CREATE INDEX idx_transaction_client ON transactions (client_id);

-- ---------------------------------------------------------------------
-- Factures : 0..1 par transaction, emise seulement si le paiement a reussi
-- ---------------------------------------------------------------------
CREATE TABLE factures (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    numero         VARCHAR(30)    NOT NULL,
    transaction_id BIGINT         NOT NULL,
    commande_id    VARCHAR(50)    NOT NULL,
    client_id      VARCHAR(50)    NOT NULL,
    montant_ht     DECIMAL(12, 3) NOT NULL,
    tva            DECIMAL(12, 3) NOT NULL,
    montant_ttc    DECIMAL(12, 3) NOT NULL,
    date_emission  DATETIME(6)    NOT NULL,
    CONSTRAINT uk_facture_numero UNIQUE (numero),
    CONSTRAINT uk_facture_transaction UNIQUE (transaction_id),
    CONSTRAINT fk_facture_transaction FOREIGN KEY (transaction_id) REFERENCES transactions (id)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- Remboursements : 0..* par transaction (totaux ou partiels)
-- ---------------------------------------------------------------------
CREATE TABLE remboursements (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id     BIGINT         NOT NULL,
    montant            DECIMAL(12, 3) NOT NULL,
    motif              VARCHAR(255)   NOT NULL,
    statut             VARCHAR(20)    NOT NULL,
    date_remboursement DATETIME(6)    NOT NULL,
    CONSTRAINT fk_remboursement_transaction FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT ck_remboursement_montant CHECK (montant > 0)
) ENGINE = InnoDB;

-- =====================================================================
-- Donnees d'exemple : 5 transactions, 3 factures, 2 remboursements
-- =====================================================================
--  id | commande | client  | montant  | methode        | statut
--  1  | CMD-0001 | CLI-001 |   89.250 | CARTE_BANCAIRE | REUSSIE
--  2  | CMD-0002 | CLI-002 |   45.000 | E_DINAR        | REMBOURSEE_PARTIELLEMENT (15.000 rembourses)
--  3  | CMD-0003 | CLI-001 | 7200.000 | CARTE_BANCAIRE | REFUSEE (plafond 5000 TND)
--  4  | CMD-0004 | CLI-003 |  120.000 | VIREMENT       | EN_ATTENTE (attend le webhook, ref SIM-VIR00004)
--  5  | CMD-0005 | CLI-002 |   60.000 | CARTE_BANCAIRE | REMBOURSEE (commande annulee)

INSERT INTO transactions (id, commande_id, client_id, montant, devise, methode, statut, reference_externe, cle_idempotence, date_creation) VALUES
 (1, 'CMD-0001', 'CLI-001',   89.250, 'TND', 'CARTE_BANCAIRE', 'REUSSIE',                  'SIM-A1B2C3D4', 'seed-cle-0001', '2026-12-01 10:15:00'),
 (2, 'CMD-0002', 'CLI-002',   45.000, 'TND', 'E_DINAR',        'REMBOURSEE_PARTIELLEMENT', 'SIM-E5F6A7B8', 'seed-cle-0002', '2026-12-03 14:40:00'),
 (3, 'CMD-0003', 'CLI-001', 7200.000, 'TND', 'CARTE_BANCAIRE', 'REFUSEE',                  'SIM-C9D0E1F2', 'seed-cle-0003', '2026-12-05 09:05:00'),
 (4, 'CMD-0004', 'CLI-003',  120.000, 'TND', 'VIREMENT',       'EN_ATTENTE',               'SIM-VIR00004', 'seed-cle-0004', '2026-12-08 16:30:00'),
 (5, 'CMD-0005', 'CLI-002',   60.000, 'TND', 'CARTE_BANCAIRE', 'REMBOURSEE',               'SIM-3A4B5C6D', 'seed-cle-0005', '2026-12-10 11:20:00');

-- Factures : HT = TTC / 1,19 (arrondi au millime) ; TVA = TTC - HT
INSERT INTO factures (id, numero, transaction_id, commande_id, client_id, montant_ht, tva, montant_ttc, date_emission) VALUES
 (1, 'FAC-2026-000001', 1, 'CMD-0001', 'CLI-001', 75.000, 14.250, 89.250, '2026-12-01 10:15:01'),
 (2, 'FAC-2026-000002', 2, 'CMD-0002', 'CLI-002', 37.815,  7.185, 45.000, '2026-12-03 14:40:01'),
 (3, 'FAC-2026-000005', 5, 'CMD-0005', 'CLI-002', 50.420,  9.580, 60.000, '2026-12-10 11:20:01');

INSERT INTO remboursements (id, transaction_id, montant, motif, statut, date_remboursement) VALUES
 (1, 2, 15.000, 'Article endommage a la livraison', 'EFFECTUE', '2026-12-06 10:00:00'),
 (2, 5, 60.000, 'Commande annulee par le client',   'EFFECTUE', '2026-12-11 08:45:00');

ALTER TABLE transactions   AUTO_INCREMENT = 6;
ALTER TABLE factures       AUTO_INCREMENT = 4;
ALTER TABLE remboursements AUTO_INCREMENT = 3;
