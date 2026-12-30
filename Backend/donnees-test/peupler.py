#!/usr/bin/env python3
"""Données de test : clients, artisans, catégories et produits dans l'application Docker locale.

    python3 Backend/donnees-test/peupler.py

Relançable : ce qui existe déjà est laissé tel quel. Aucun mot de passe ici, ils sont lus
dans le realm de test et dans docker-compose.yml.
"""
import json, re, urllib.error, urllib.parse, urllib.request
from pathlib import Path

RACINE = Path(__file__).resolve().parents[2]
KEYCLOAK = 'http://localhost:8089'
API = 'http://localhost:8085/catalogue'

CLIENTS = [('client2', 'Amira', 'Ben Salah'), ('client3', 'Youssef', 'Trabelsi'),
           ('client4', 'Nour', 'Gharbi'), ('client5', 'Karim', 'Jlassi')]
ARTISANS = [('artisan2', 'Salma', 'Mansour'), ('artisan3', 'Hedi', 'Bouazizi'), ('artisan4', 'Rim', 'Ferchichi')]

# (nom, description, prix en DT, stock) ; un stock de 0 ou 1 sert à tester la rupture
CATALOGUE = {
    ('Poterie', 'tunis', 'artisan'): [
        ('Assiette peinte de Nabeul', 'Assiette en terre cuite, motif poisson bleu', 28, 25),
        ('Tajine en terre cuite', 'Plat à couvercle conique pour la cuisson lente', 45, 12),
        ('Jarre de Guellala', 'Grande jarre tournée à la main à Djerba', 120, 4),
        ('Service à café émaillé', 'Six tasses et un plateau, émail vert', 85, 9),
        ('Lampe ajourée en argile', 'Lumière chaude à travers un décor percé', 62, 7)],
    ('Tapis', 'kairouan', 'artisan2'): [
        ('Tapis de Kairouan 2x3', 'Laine nouée main, médaillon central', 850, 3),
        ('Kilim berbère rayé', 'Tissage plat aux couleurs naturelles', 320, 6),
        ('Margoum de Gabès', 'Motifs géométriques rouges et noirs', 410, 5),
        ('Descente de lit en laine', 'Petit tapis épais, teintes écrues', 95, 14),
        ('Tapis Alloucha', 'Laine blanche à poils longs', 640, 1)],
    ('Cuir', 'sfax', 'artisan3'): [
        ('Sac cabas en cuir', 'Cuir tanné végétal, anses cousues main', 145, 10),
        ('Babouches homme', 'Cuir souple couleur miel', 55, 30),
        ('Balgha femme brodée', 'Babouches brodées au fil doré', 68, 18),
        ('Portefeuille artisanal', 'Huit cartes et une poche à monnaie', 39, 22),
        ('Pouf en cuir', 'Livré non rempli, coutures apparentes', 110, 0)],
    ("Bois d'olivier", 'sousse', 'artisan4'): [
        ('Planche à découper', 'Une seule pièce de bois d’olivier', 35, 40),
        ('Saladier en olivier', 'Tourné puis huilé, veinage unique', 75, 11),
        ('Mortier et pilon', 'Pour les épices et l’ail', 32, 16),
        ('Couverts à salade', 'Cuillère et fourchette assorties', 18, 50),
        ('Jeu d’échecs sculpté', 'Plateau et pièces en olivier', 190, 2)],
    ('Bijoux', 'djerba', 'artisan3'): [
        ('Khomsa en argent', 'Pendentif main de Fatma ciselé', 90, 15),
        ('Bracelet berbère', 'Argent et émail coloré', 130, 8),
        ('Boucles en corail', 'Montées sur argent', 115, 6),
        ('Collier Skhab', 'Perles parfumées à l’ambre', 75, 13),
        ('Bague fibule', 'Forme inspirée de la khlel', 48, 20)],
    ('Textile', 'mahdia', 'artisan2'): [
        ('Fouta rayée', 'Coton, usage plage ou hammam', 22, 60),
        ('Couverture en laine', 'Tissée sur métier traditionnel', 160, 7),
        ('Coussin brodé', 'Housse à motif de Raf Raf', 42, 19),
        ('Nappe en lin', 'Bordure brodée main, six couverts', 98, 9),
        ('Chéchia rouge', 'Laine feutrée de la médina de Tunis', 30, 27)],
    ('Vannerie', 'tozeur', 'artisan4'): [
        ('Panier en palmier', 'Grand couffin à deux anses', 27, 33),
        ('Corbeille à pain', 'Feuilles de palmier tressées serré', 16, 45),
        ('Chapeau en alfa', 'Large bord, léger', 24, 21),
        ('Set de table tressé', 'Lot de quatre', 34, 17),
        ('Suspension en alfa', 'Abat-jour tressé, diamètre 45 cm', 78, 1)],
    ('Verre soufflé', 'bizerte', 'artisan'): [
        ('Carafe soufflée', 'Verre teinté bleu, bulles apparentes', 52, 12),
        ('Verres à thé, lot de 6', 'Liseré doré', 38, 24),
        ('Vase goutte', 'Soufflé à la bouche, ambre', 66, 8),
        ('Photophore coloré', 'Pour bougie chauffe-plat', 19, 36),
        ('Lanterne de Sidi Bou', 'Fer forgé blanc et verre', 105, 0)],
}


def appel(url, jeton=None, corps=None, formulaire=None):
    donnees = json.dumps(corps).encode() if corps is not None else None
    entetes = {'Content-Type': 'application/json'} if corps is not None else {}
    if formulaire:
        donnees = urllib.parse.urlencode(formulaire).encode()
    if jeton:
        entetes['Authorization'] = 'Bearer ' + jeton
    with urllib.request.urlopen(urllib.request.Request(url, donnees, entetes), timeout=30) as r:
        texte = r.read()
    return json.loads(texte) if texte else None


def jeton(realm, client, utilisateur, mot_de_passe, secret=None):
    champs = {'grant_type': 'password', 'client_id': client, 'username': utilisateur, 'password': mot_de_passe}
    if secret:
        champs['client_secret'] = secret
    return appel(f'{KEYCLOAK}/realms/{realm}/protocol/openid-connect/token', formulaire=champs)['access_token']


def main():
    fichier = RACINE / 'Backend/keycloak/tunicraft-realm.json'
    realm = json.loads(fichier.read_text())
    comptes = {u['username']: u for u in realm['users']}
    secret = next(c['secret'] for c in realm['clients'] if c['clientId'] == 'gateway')

    # clients et artisans : dans le Keycloak déjà créé (le fichier du realm n'est relu que sur une base vide)
    compose = (RACINE / 'docker-compose.yml').read_text()
    lire = lambda cle: re.search(cle + r':\s*"?([^"\s]+)', compose).group(1)
    admin = jeton('master', 'admin-cli', lire('KC_BOOTSTRAP_ADMIN_USERNAME'), lire('KC_BOOTSTRAP_ADMIN_PASSWORD'))
    nouveaux = [c[0] for c in CLIENTS + ARTISANS]
    manquants = [n for n in nouveaux if n not in comptes]
    assert not manquants, f'absents du realm : {manquants}'
    r = appel(f'{KEYCLOAK}/admin/realms/tunicraft/partialImport', admin,
              {'ifResourceExists': 'SKIP', 'users': [comptes[n] for n in nouveaux]})
    print(f"comptes : {r['added']} ajoutés, {r['skipped']} déjà là")

    def connecter(nom):
        return jeton('tunicraft', 'gateway', nom, comptes[nom]['credentials'][0]['value'], secret)

    existantes = {c['nom']: c['id'] for c in appel(API + '/categories')}
    presents = {p['nom'] for p in appel(API + '/produits?size=100')['content']}
    crees = 0
    for (categorie, ville, proprietaire), produits in CATALOGUE.items():
        if categorie not in existantes:
            existantes[categorie] = appel(API + '/categories', connecter('admin'),
                                          {'nom': categorie, 'description': ''})['id']
        artisan = connecter(proprietaire)
        for nom, description, prix, stock in produits:
            if nom in presents:
                continue
            appel(API + '/produits', artisan, {
                'nom': nom, 'description': description, 'prix': prix, 'categorieId': existantes[categorie],
                'images': [], 'quantiteInitiale': stock, 'seuilAlerte': 2, 'adresseAtelier': ville})
            crees += 1
    total = appel(API + '/produits?size=1')['page']['totalElements']
    print(f'produits : {crees} ajoutés, {total} en vente')


if __name__ == '__main__':
    main()
