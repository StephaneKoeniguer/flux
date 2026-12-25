package fr.flux.reglages;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Lit et écrit les réglages dans un fichier texte « clé=valeur » (format Properties). */
public final class FichierReglages {

    private final Path fichier;

    public FichierReglages(Path dossierDonnees) {
        this.fichier = dossierDonnees.resolve("reglages.properties");
    }

    /** Les réglages enregistrés, ou ceux par défaut si le fichier n'existe pas ou est illisible. */
    public Reglages charger() {
        Reglages defaut = Reglages.parDefaut();
        if (!Files.isRegularFile(fichier)) {
            return defaut;
        }
        Properties p = new Properties();
        try (Reader lecteur = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            p.load(lecteur);
        } catch (IOException e) {
            System.err.println("Réglages illisibles, valeurs par défaut utilisées : " + e.getMessage());
            return defaut;
        }
        String dossier = p.getProperty("dossier");
        return new Reglages(
                dossier != null && !dossier.isBlank() ? Path.of(dossier) : defaut.dossierTelechargements(),
                entier(p, "limiteDescendante", defaut.limiteDescendante()),
                entier(p, "limiteMontante", defaut.limiteMontante()),
                entier(p, "telechargementsSimultanes", defaut.telechargementsSimultanes()),
                booleen(p, "garderDansBarre", defaut.garderDansBarre()),
                booleen(p, "themeSombre", defaut.themeSombre()));
    }

    public void enregistrer(Reglages r) throws IOException {
        Properties p = new Properties();
        p.setProperty("dossier", r.dossierTelechargements().toString());
        p.setProperty("limiteDescendante", String.valueOf(r.limiteDescendante()));
        p.setProperty("limiteMontante", String.valueOf(r.limiteMontante()));
        p.setProperty("telechargementsSimultanes", String.valueOf(r.telechargementsSimultanes()));
        p.setProperty("garderDansBarre", String.valueOf(r.garderDansBarre()));
        p.setProperty("themeSombre", String.valueOf(r.themeSombre()));

        Files.createDirectories(fichier.getParent());
        // On écrit dans un fichier temporaire puis on le renomme : si l'écriture est
        // interrompue (plantage, coupure), l'ancien fichier reste intact.
        Path temporaire = fichier.resolveSibling(fichier.getFileName() + ".tmp");
        try (Writer ecrivain = Files.newBufferedWriter(temporaire, StandardCharsets.UTF_8)) {
            p.store(ecrivain, "Réglages de Flux");
        }
        Files.move(temporaire, fichier, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static int entier(Properties p, String cle, int defaut) {
        try {
            return Integer.parseInt(p.getProperty(cle, "").trim());
        } catch (NumberFormatException e) {
            return defaut;
        }
    }

    private static boolean booleen(Properties p, String cle, boolean defaut) {
        String v = p.getProperty(cle);
        return v == null ? defaut : Boolean.parseBoolean(v.trim());
    }
}
