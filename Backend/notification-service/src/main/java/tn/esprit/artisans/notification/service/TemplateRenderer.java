package tn.esprit.artisans.notification.service;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Remplace les variables {{nom}} d'un modèle par les valeurs reçues.
 * Exemple : "Votre commande {{numeroCommande}} est payée." + {numeroCommande=CMD-154}
 *        -> "Votre commande CMD-154 est payée."
 */
@Component
public class TemplateRenderer {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*(\\w+)\\s*}}");

    public Rendu rendre(String modele, Map<String, String> variables) {
        Set<String> manquantes = new LinkedHashSet<>();
        Matcher m = VARIABLE.matcher(modele);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String nom = m.group(1);
            String valeur = variables.get(nom);
            if (valeur == null) {
                manquantes.add(nom);
                valeur = m.group(0);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(valeur));
        }
        m.appendTail(sb);
        return new Rendu(sb.toString(), manquantes);
    }

    /** Texte généré + noms des variables absentes de l'événement. */
    public record Rendu(String texte, Set<String> variablesManquantes) {
    }
}
