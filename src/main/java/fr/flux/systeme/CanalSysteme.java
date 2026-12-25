package fr.flux.systeme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Le point de passage de tout ce que le système envoie à Flux : liens magnet et fichiers .torrent
 * ouverts depuis le navigateur ou le Finder, demande de réafficher la fenêtre, demande de quitter.
 * <p>
 * Ces demandes peuvent arriver très tôt, avant même que la fenêtre existe (un lien magnet cliqué
 * lance Flux). Elles sont alors mises de côté, puis transmises dès que l'application se connecte.
 * Toutes les méthodes sont appelables depuis n'importe quel thread.
 */
public final class CanalSysteme {

    private static final List<List<String>> enAttente = new ArrayList<>();
    private static Consumer<List<String>> destinataire;
    private static Runnable surQuitter;
    private static boolean quitterDemande;

    private CanalSysteme() {}

    /**
     * Reçoit des arguments : liens magnet, chemins de fichiers .torrent.
     * Une liste vide veut simplement dire « montre-toi » (Flux relancé alors qu'il tournait déjà).
     */
    public static void recevoir(List<String> arguments) {
        Consumer<List<String>> cible;
        synchronized (CanalSysteme.class) {
            cible = destinataire;
            if (cible == null) {
                enAttente.add(List.copyOf(arguments));
                return;
            }
        }
        cible.accept(List.copyOf(arguments));
    }

    public static void demanderFermeture() {
        Runnable action;
        synchronized (CanalSysteme.class) {
            action = surQuitter;
            if (action == null) {
                quitterDemande = true;
                return;
            }
        }
        action.run();
    }

    /** Branche l'application : les demandes en attente lui sont transmises tout de suite. */
    public static void connecter(Consumer<List<String>> recepteur, Runnable quitter) {
        List<List<String>> enRetard;
        boolean quitterEnRetard;
        synchronized (CanalSysteme.class) {
            destinataire = recepteur;
            surQuitter = quitter;
            enRetard = new ArrayList<>(enAttente);
            enAttente.clear();
            quitterEnRetard = quitterDemande;
        }
        enRetard.forEach(recepteur);
        if (quitterEnRetard) {
            quitter.run();
        }
    }
}
