package fr.flux.systeme;

import fr.flux.util.Systeme;

import java.awt.AWTException;
import java.awt.EventQueue;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.Toolkit;
import java.awt.TrayIcon;
import java.net.URL;

/**
 * L'icône de Flux dans la barre des menus (macOS) ou la zone de notification (Windows, certains Linux).
 * <p>
 * Elle utilise AWT, l'ancienne bibliothèque graphique de Java, car JavaFX ne sait pas le faire.
 * Les deux cohabitent, mais chacune a son propre thread : le code AWT s'exécute sur l'« EDT »
 * ({@link EventQueue#invokeLater}), et ce qui touche à JavaFX doit repasser par Platform.runLater.
 */
public final class BarreSysteme {

    private TrayIcon icone;

    /** false sur les bureaux Linux qui n'ont pas de zone de notification (GNOME, notamment). */
    public static boolean disponible() {
        try {
            return SystemTray.isSupported();
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * @param afficher appelé (sur le thread AWT) pour réafficher la fenêtre
     * @param quitter  appelé (sur le thread AWT) pour quitter Flux
     */
    public void installer(Runnable afficher, Runnable quitter) {
        EventQueue.invokeLater(() -> {
            PopupMenu menu = new PopupMenu();
            MenuItem ouvrir = new MenuItem("Ouvrir Flux");
            ouvrir.addActionListener(e -> afficher.run());
            MenuItem fermer = new MenuItem("Quitter Flux");
            fermer.addActionListener(e -> quitter.run());
            menu.add(ouvrir);
            menu.addSeparator();
            menu.add(fermer);

            TrayIcon nouvelle = new TrayIcon(image(), "Flux", menu);
            nouvelle.setImageAutoSize(true);
            nouvelle.addActionListener(e -> afficher.run());   // double-clic sous Windows
            try {
                SystemTray.getSystemTray().add(nouvelle);
                icone = nouvelle;
            } catch (AWTException e) {
                System.err.println("Icône de barre système indisponible : " + e.getMessage());
            }
        });
    }

    public void notifier(String titre, String message) {
        EventQueue.invokeLater(() -> {
            if (icone != null) {
                icone.displayMessage(titre, message, TrayIcon.MessageType.INFO);
            }
        });
    }

    public void retirer() {
        EventQueue.invokeLater(() -> {
            if (icone != null) {
                SystemTray.getSystemTray().remove(icone);
                icone = null;
            }
        });
    }

    private static Image image() {
        // macOS affiche les icônes de la barre des menus en 22 points : 44 pixels sur écran Retina
        String nom = Systeme.ACTUEL == Systeme.MAC ? "barre-44.png" : "barre-32.png";
        URL url = BarreSysteme.class.getResource("/fr/flux/icones/" + nom);
        return Toolkit.getDefaultToolkit().getImage(url);
    }
}
