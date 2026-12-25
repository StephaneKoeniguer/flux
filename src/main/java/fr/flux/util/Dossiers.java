package fr.flux.util;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Les emplacements standards de Flux, selon le système. */
public final class Dossiers {

    private Dossiers() {}

    /**
     * Le dossier où Flux range ses propres fichiers (réglages, reprise des téléchargements…) :
     * <ul>
     *     <li>macOS : ~/Library/Application Support/Flux</li>
     *     <li>Windows : %APPDATA%\Flux</li>
     *     <li>Linux : ~/.local/share/flux (ou $XDG_DATA_HOME/flux)</li>
     * </ul>
     * La variable d'environnement FLUX_DONNEES permet de le changer (pratique pour tester).
     */
    public static Path donnees() {
        String force = System.getenv("FLUX_DONNEES");
        if (force != null && !force.isBlank()) {
            return Path.of(force);
        }
        Path maison = Path.of(System.getProperty("user.home"));
        return switch (Systeme.ACTUEL) {
            case MAC -> maison.resolve("Library").resolve("Application Support").resolve("Flux");
            case WINDOWS -> {
                String appData = System.getenv("APPDATA");
                Path base = appData != null ? Path.of(appData) : maison.resolve("AppData").resolve("Roaming");
                yield base.resolve("Flux");
            }
            case LINUX -> {
                String xdg = System.getenv("XDG_DATA_HOME");
                Path base = xdg != null && !xdg.isBlank() ? Path.of(xdg) : maison.resolve(".local").resolve("share");
                yield base.resolve("flux");
            }
        };
    }

    /** Le dossier de téléchargement proposé au premier lancement : Téléchargements/Flux. */
    public static Path telechargementsParDefaut() {
        Path maison = Path.of(System.getProperty("user.home"));
        Path base = maison.resolve("Downloads");
        if (!Files.isDirectory(base)) {
            // Sur un Linux en français, le dossier s'appelle souvent « Téléchargements »
            try {
                Path francais = maison.resolve("Téléchargements");
                if (Files.isDirectory(francais)) {
                    base = francais;
                }
            } catch (InvalidPathException e) {
                // système de fichiers qui n'accepte pas les accents : on garde Downloads
            }
        }
        return base.resolve("Flux");
    }
}
