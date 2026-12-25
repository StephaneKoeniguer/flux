package fr.flux.util;

import java.util.Locale;

/** Le système d'exploitation sur lequel tourne Flux. */
public enum Systeme {
    MAC, WINDOWS, LINUX;

    public static final Systeme ACTUEL = detecter(System.getProperty("os.name", ""));

    static Systeme detecter(String nom) {
        String n = nom.toLowerCase(Locale.ROOT);
        if (n.contains("mac") || n.contains("darwin")) {
            return MAC;
        }
        if (n.contains("win")) {
            return WINDOWS;
        }
        return LINUX;
    }
}
