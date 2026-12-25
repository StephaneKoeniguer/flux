package fr.flux.reglages;

import fr.flux.util.Dossiers;

import java.nio.file.Path;

/**
 * Les préférences de l'utilisateur. Immuable : pour changer un réglage, on crée un nouvel objet
 * (avec les méthodes « avec… »).
 *
 * @param dossierTelechargements     où enregistrer les nouveaux téléchargements
 * @param limiteDescendante          en Ko/s, 0 = pas de limite
 * @param limiteMontante             en Ko/s, 0 = pas de limite
 * @param telechargementsSimultanes  nombre de torrents téléchargés en même temps (les autres attendent)
 * @param garderDansBarre            fermer la fenêtre laisse Flux tourner dans la barre des menus
 * @param themeSombre                thème sombre ou clair
 */
public record Reglages(
        Path dossierTelechargements,
        int limiteDescendante,
        int limiteMontante,
        int telechargementsSimultanes,
        boolean garderDansBarre,
        boolean themeSombre) {

    public static final int MAX_SIMULTANES = 20;

    public Reglages {
        // Le constructeur compact d'un record sert à valider et à corriger les valeurs
        if (dossierTelechargements == null) {
            dossierTelechargements = Dossiers.telechargementsParDefaut();
        }
        limiteDescendante = Math.max(0, limiteDescendante);
        limiteMontante = Math.max(0, limiteMontante);
        telechargementsSimultanes = Math.clamp(telechargementsSimultanes, 1, MAX_SIMULTANES);
    }

    public static Reglages parDefaut() {
        return new Reglages(Dossiers.telechargementsParDefaut(), 0, 0, 3, true, true);
    }
}
