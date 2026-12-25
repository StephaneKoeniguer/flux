package fr.flux.systeme;

import fr.flux.util.Systeme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Fait de Flux l'application qui ouvre les liens magnet (et les fichiers .torrent sous Linux).
 * <ul>
 *     <li>macOS : rien à faire ici, l'installeur déclare Flux auprès du système (Info.plist).</li>
 *     <li>Windows : on écrit la déclaration du protocole « magnet » dans le registre de l'utilisateur
 *     (HKEY_CURRENT_USER, aucun droit administrateur nécessaire).</li>
 *     <li>Linux : on désigne le raccourci de Flux comme gestionnaire par défaut avec xdg-mime.</li>
 * </ul>
 */
public final class AssociationLiens {

    /** Nom du raccourci créé par l'installeur .deb (jpackage : « nom-du-paquet-NomApp.desktop »). */
    static final String RACCOURCI_LINUX = "flux-Flux.desktop";

    private AssociationLiens() {}

    /**
     * Le chemin du programme Flux installé. jpackage le fournit dans la propriété système
     * « jpackage.app-path » ; elle est absente quand on lance Flux avec ./gradlew run.
     */
    public static Optional<String> programmeInstalle() {
        return Optional.ofNullable(System.getProperty("jpackage.app-path")).filter(s -> !s.isBlank());
    }

    /** true si l'association peut être faite depuis l'application sur ce système. */
    public static boolean possible() {
        return Systeme.ACTUEL != Systeme.MAC && programmeInstalle().isPresent();
    }

    public static void associer() throws IOException, InterruptedException {
        String programme = programmeInstalle()
                .orElseThrow(() -> new IOException("Flux doit être installé pour être associé aux liens magnet."));
        switch (Systeme.ACTUEL) {
            case WINDOWS -> {
                // On passe par un fichier .reg plutôt que par « reg add » : les guillemets autour
                // du chemin du programme y sont écrits sans ambiguïté.
                Path fichier = Files.createTempFile("flux-magnet", ".reg");
                try {
                    Files.writeString(fichier, contenuRegistre(programme), StandardCharsets.UTF_16LE);
                    executer(List.of("reg", "import", fichier.toString()));
                } finally {
                    Files.deleteIfExists(fichier);
                }
            }
            case LINUX -> {
                executer(List.of("xdg-mime", "default", RACCOURCI_LINUX, "x-scheme-handler/magnet"));
                executer(List.of("xdg-mime", "default", RACCOURCI_LINUX, "application/x-bittorrent"));
            }
            case MAC -> throw new IOException("Sur macOS, l'association est faite par l'installeur.");
        }
    }

    /** Le contenu du fichier .reg qui déclare Flux comme programme des liens magnet. */
    static String contenuRegistre(String programme) {
        // Dans un .reg, les \ et les " d'une valeur s'écrivent \\ et \"
        String chemin = programme.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\uFEFFWindows Registry Editor Version 5.00\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\magnet]\r\n"
                + "@=\"URL:Lien magnet\"\r\n"
                + "\"URL Protocol\"=\"\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\magnet\\DefaultIcon]\r\n"
                + "@=\"\\\"" + chemin + "\\\",0\"\r\n\r\n"
                + "[HKEY_CURRENT_USER\\Software\\Classes\\magnet\\shell\\open\\command]\r\n"
                + "@=\"\\\"" + chemin + "\\\" \\\"%1\\\"\"\r\n";
    }

    private static void executer(List<String> commande) throws IOException, InterruptedException {
        Process processus = new ProcessBuilder(commande).redirectErrorStream(true).start();
        String sortie = new String(processus.getInputStream().readAllBytes());
        if (processus.waitFor() != 0) {
            throw new IOException("La commande " + commande.get(0) + " a échoué : " + sortie.strip());
        }
    }
}
