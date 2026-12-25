package fr.flux.moteur;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Les fichiers de reprise : un fichier &lt;hash&gt;.resume par torrent.
 * <p>
 * Ils contiennent ce que libtorrent appelle les « resume data » : les infos du torrent, le dossier
 * de destination, les morceaux déjà téléchargés, l'état (en pause ou non)… Au redémarrage, Flux
 * relit ces fichiers et reprend chaque téléchargement là où il en était, sans tout revérifier.
 */
final class Reprises {

    private static final Pattern HASH = Pattern.compile("[0-9a-f]{40}");
    private static final String EXTENSION = ".resume";

    private final Path dossier;

    Reprises(Path dossier) {
        this.dossier = dossier;
    }

    void enregistrer(String id, byte[] contenu) throws IOException {
        Path fichier = fichier(id);
        Files.createDirectories(dossier);
        // Écriture dans un fichier temporaire puis renommage : en cas de plantage au milieu,
        // l'ancien fichier de reprise reste intact.
        Path temporaire = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        Files.write(temporaire, contenu);
        Files.move(temporaire, fichier, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    void supprimer(String id) throws IOException {
        Files.deleteIfExists(fichier(id));
    }

    /** Tous les fichiers de reprise présents. */
    List<Path> tous() throws IOException {
        List<Path> fichiers = new ArrayList<>();
        if (!Files.isDirectory(dossier)) {
            return fichiers;
        }
        try (DirectoryStream<Path> contenu = Files.newDirectoryStream(dossier, "*" + EXTENSION)) {
            contenu.forEach(fichiers::add);
        }
        return fichiers;
    }

    private Path fichier(String id) {
        // L'identifiant devient un nom de fichier : on vérifie qu'il n'est qu'un hash hexadécimal,
        // pour qu'il ne puisse jamais désigner un fichier ailleurs (« ../../… »).
        if (!HASH.matcher(id).matches()) {
            throw new IllegalArgumentException("Identifiant de torrent invalide : " + id);
        }
        return dossier.resolve(id + EXTENSION);
    }
}
