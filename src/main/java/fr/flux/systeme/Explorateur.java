package fr.flux.systeme;

import fr.flux.util.Systeme;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Montre un fichier ou un dossier dans le Finder, l'Explorateur Windows ou le gestionnaire de fichiers. */
public final class Explorateur {

    private Explorateur() {}

    /** Sélectionne l'élément dans son dossier ; s'il n'existe pas (encore), ouvre le dossier parent. */
    public static void montrer(Path chemin) throws IOException {
        Path cible = Files.exists(chemin) ? chemin : chemin.getParent();
        if (cible == null || !Files.exists(cible)) {
            throw new IOException("Le dossier n'existe pas : " + chemin);
        }
        List<String> commande = switch (Systeme.ACTUEL) {
            case MAC -> List.of("open", "-R", cible.toString());
            case WINDOWS -> List.of("explorer.exe", "/select," + cible);
            // xdg-open ne sait pas « sélectionner » : on ouvre le dossier qui contient l'élément
            case LINUX -> List.of("xdg-open", (Files.isDirectory(cible) ? cible : cible.getParent()).toString());
        };
        // start() lance la commande sans attendre sa fin : l'interface ne se fige pas
        new ProcessBuilder(commande).redirectErrorStream(true).start();
    }
}
