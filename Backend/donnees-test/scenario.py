#!/usr/bin/env python3
"""Activité de test pour voir l'algorithme du service Commun : consultations, commandes payées,
livraisons et avis de client2 à client5. À lancer après peupler.py.

    python3 Backend/donnees-test/scenario.py

Relançable : un client qui a déjà des commandes n'en reçoit pas d'autres.
"""
import json, sys, time
from datetime import date

sys.dont_write_bytecode = True
from peupler import API as CATALOGUE_API, RACINE, appel, jeton

BASE = 'http://localhost:8085'
REALM = json.loads((RACINE / 'Backend/keycloak/tunicraft-realm.json').read_text())
COMPTES = {u['username']: u for u in REALM['users']}
SECRET = next(c['secret'] for c in REALM['clients'] if c['clientId'] == 'gateway')

# Ce qu'on doit retrouver : Tajine + Planche, Fouta + Panier et Khomsa + Boucles s'achètent ensemble
COMMANDES = {
    'client2': [['Tajine en terre cuite', 'Planche à découper', 'Mortier et pilon'],
                ['Assiette peinte de Nabeul', 'Saladier en olivier']],
    'client3': [['Tajine en terre cuite', 'Planche à découper'], ['Fouta rayée', 'Panier en palmier'],
                ['Kilim berbère rayé']],
    'client4': [['Khomsa en argent', 'Boucles en corail'], ['Tajine en terre cuite', 'Planche à découper'],
                ['Coussin brodé']],
    'client5': [['Fouta rayée', 'Panier en palmier', 'Chapeau en alfa'], ['Sac cabas en cuir', 'Portefeuille artisanal'],
                ['Khomsa en argent', 'Boucles en corail']],
}
NON_LIVREES = {('client3', 2), ('client4', 2)}   # payées seulement, pour voir les deux états
CONSULTATIONS = {  # produits regardés sans être achetés
    'client2': ['Jarre de Guellala', 'Service à café émaillé', 'Couverts à salade'],
    'client3': ['Margoum de Gabès', 'Descente de lit en laine', 'Nappe en lin'],
    'client4': ['Bracelet berbère', 'Collier Skhab', 'Bague fibule'],
    'client5': ['Babouches homme', 'Corbeille à pain', 'Set de table tressé'],
}
AVIS = [  # seulement sur des produits livrés
    ('client2', 'Tajine en terre cuite', 5, 'Cuisson parfaite, très belle pièce.'),
    ('client3', 'Tajine en terre cuite', 4, 'Très bon plat, un peu lourd.'),
    ('client4', 'Tajine en terre cuite', 5, 'Je le recommande.'),
    ('client2', 'Planche à découper', 5, 'Bois magnifique.'),
    ('client3', 'Planche à découper', 5, 'Solide et bien finie.'),
    ('client2', 'Mortier et pilon', 3, 'Correct, un peu petit.'),
    ('client2', 'Assiette peinte de Nabeul', 4, 'Jolies couleurs.'),
    ('client3', 'Fouta rayée', 4, 'Douce et légère.'),
    ('client5', 'Fouta rayée', 3, 'Couleur plus claire que prévu.'),
    ('client5', 'Panier en palmier', 5, 'Grand et résistant.'),
    ('client4', 'Khomsa en argent', 4, 'Fine et élégante.'),
    ('client5', 'Boucles en corail', 5, 'Un très beau cadeau.'),
    ('client5', 'Sac cabas en cuir', 2, 'Une couture s’est défaite.'),
    ('client5', 'Portefeuille artisanal', 5, 'Cuir de qualité.'),
]


def connecter(nom):
    return jeton('tunicraft', 'gateway', nom, COMPTES[nom]['credentials'][0]['value'], SECRET)


def attendre(cherche, quoi):
    for _ in range(30):
        trouve = cherche()
        if trouve:
            return trouve
        time.sleep(1)
    raise SystemExit('toujours rien après 30 s : ' + quoi)


def livrer(commande_id, client, tournee_id):
    admin = connecter('admin')
    liv = attendre(lambda: next((l for l in appel(BASE + '/api/livraisons', admin) if l['commandeId'] == commande_id), None),
                   f'livraison de la commande {commande_id}')
    url = f"{BASE}/api/livraisons/{liv['id']}"
    appel(f'{url}/affecter?tourneeId={tournee_id}', admin, {})
    return liv['id']


def main():
    ids = {p['nom']: p['id'] for p in appel(CATALOGUE_API + '/produits?size=100')['content']}

    a_livrer = []
    for client, commandes in COMMANDES.items():
        t = connecter(client)
        if appel(BASE + '/commandes?size=1', t)['content']:
            print(f'{client} : a déjà des commandes, rien à faire')
            continue
        for nom in CONSULTATIONS[client] + [p for c in commandes for p in c]:
            appel(BASE + '/commun/consultations', t, {'produitId': ids[nom]})
        u = COMPTES[client]
        for n, produits in enumerate(commandes):
            for nom in produits:
                appel(BASE + '/paniers/me/lignes', t, {'produitId': ids[nom], 'quantite': 1})
            c = appel(BASE + '/commandes', t, {
                'adresseLivraison': '12 rue de test, Tunis', 'methodePaiement': 'CARTE_BANCAIRE',
                'destinataireNom': f"{u['firstName']} {u['lastName']}", 'destinataireTelephone': '20 000 000'})
            print(f"{client} : commande {c['id']} {c['statut']} ({', '.join(produits)})")
            if (client, n) not in NON_LIVREES:
                a_livrer.append((c['id'], client))

    if a_livrer:
        admin = connecter('admin')
        livreur = next((l for l in appel(BASE + '/api/livreurs', admin) if l['compte'] == 'livreur'), None) or appel(
            BASE + '/api/livreurs', admin, {'nom': 'Test', 'prenom': 'Livreur', 'telephone': '20000001',
                                            'vehicule': 'camionnette', 'statut': 'DISPONIBLE', 'compte': 'livreur'})
        tournee = appel(f"{BASE}/api/tournees/livreur/{livreur['id']}", admin,
                        {'date': date.today().isoformat(), 'zone': 'Données de test'})['id']
        livraisons = [(livrer(cid, client, tournee), cid, client) for cid, client in a_livrer]
        for lid, _, _ in livraisons:
            appel(f'{BASE}/api/livraisons/{lid}/collecter', connecter('admin'), {})
        appel(f'{BASE}/api/tournees/{tournee}/demarrer', connecter('admin'), {})
        for lid, cid, client in livraisons:
            appel(f'{BASE}/api/livraisons/{lid}/demarrer', connecter('admin'), {})
            code = appel(f'{BASE}/api/livraisons/commande/{cid}/code', connecter(client))['codeConfirmation']
            appel(f'{BASE}/api/livraisons/{lid}/confirmer?code={code}', connecter('admin'), {})
        appel(f'{BASE}/api/tournees/{tournee}/terminer', connecter('admin'), {})
        print(f'{len(livraisons)} commandes livrées (tournée {tournee})')
        for cid, client in a_livrer:
            attendre(lambda: appel(f'{BASE}/commandes/{cid}', connecter(client))['statut'] == 'LIVREE',
                     f'commande {cid} marquée livrée')

    publies = deja = 0
    for client, nom, note, texte in AVIS:
        try:
            appel(BASE + '/api/avis', connecter(client), {'produitId': ids[nom], 'note': note, 'commentaire': texte})
            publies += 1
        except Exception as e:
            if getattr(e, 'code', None) != 409:
                print(f'avis refusé ({client}, {nom}) :', e, getattr(e, 'read', lambda: b'')()[:200])
            else:
                deja += 1
    print(f'avis : {publies} publiés, {deja} déjà là')


if __name__ == '__main__':
    main()
