package fr.flux.util;

/** Mise en forme des nombres pour l'affichage. */
public final class Format {

    private Format() {}

    public static String octets(long n) {
        String[] unites = {"o", "Ko", "Mo", "Go", "To"};
        double valeur = n;
        int i = 0;
        while (valeur >= 1024 && i < unites.length - 1) {
            valeur /= 1024;
            i++;
        }
        return i == 0 ? n + " o" : String.format("%.1f %s", valeur, unites[i]);
    }

    /** Une durée lisible : « 45 s », « 12 min », « 2 h 05 », « 3 j 4 h ». Vide si inconnue (négative). */
    public static String duree(long secondes) {
        if (secondes < 0) {
            return "";
        }
        if (secondes < 60) {
            return secondes + " s";
        }
        long minutes = secondes / 60;
        if (minutes < 60) {
            return minutes + " min";
        }
        long heures = minutes / 60;
        if (heures < 24) {
            return String.format("%d h %02d", heures, minutes % 60);
        }
        return (heures / 24) + " j " + (heures % 24) + " h";
    }
}
