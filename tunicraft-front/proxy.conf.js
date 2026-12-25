/**
 * Proxy du serveur de developpement Angular (npm start).
 * Le navigateur ne parle qu'a http://localhost:4200 ; ce fichier relaie vers le backend (non modifie).
 *
 * Assistant en mode Claude (facultatif) : definir la variable d'environnement ANTHROPIC_API_KEY
 * avant "npm start". La cle est ajoutee ICI, cote serveur de developpement : elle n'arrive jamais
 * dans le navigateur. Sans cle, l'assistant fonctionne en mode local.
 */
const cle = process.env.ANTHROPIC_API_KEY || '';

module.exports = {
  '/realms': { target: 'http://localhost:8080', secure: false, changeOrigin: true },
  '/paiements': { target: 'http://localhost:8085', secure: false, changeOrigin: true },
  '/factures': { target: 'http://localhost:8085', secure: false, changeOrigin: true },
  '/gateway-health': {
    target: 'http://localhost:8085',
    secure: false,
    changeOrigin: true,
    pathRewrite: { '^/gateway-health': '/actuator/health' },
  },
  '/simulation': { target: 'http://localhost:8084', secure: false, changeOrigin: true },
  '/paiement-health': {
    target: 'http://localhost:8084',
    secure: false,
    changeOrigin: true,
    pathRewrite: { '^/paiement-health': '/actuator/health' },
  },
  '/claude': {
    target: 'https://api.anthropic.com',
    secure: true,
    changeOrigin: true,
    pathRewrite: { '^/claude': '' },
    headers: {
      'x-api-key': cle,
      'anthropic-version': '2023-06-01',
      // La requete vient du serveur de dev, mais garde l'en-tete Origin du navigateur
      'anthropic-dangerous-direct-browser-access': 'true',
    },
  },
};

if (!cle) {
  console.log('[assistant] ANTHROPIC_API_KEY absente : assistant en mode local.');
} else {
  console.log('[assistant] Mode Claude actif (cle lue depuis ANTHROPIC_API_KEY).');
}
