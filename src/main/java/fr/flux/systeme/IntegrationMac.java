package fr.flux.systeme;

import java.awt.Desktop;
import java.awt.desktop.AppReopenedListener;
import java.io.File;
import java.util.List;

/**
 * Sur macOS, un lien magnet cliqué ou un .torrent ouvert depuis le Finder n'arrive pas en argument
 * du programme : le système envoie un « Apple Event » à l'application. Java les reçoit via
 * {@link Desktop}. Ces gestionnaires doivent être installés tôt, avant le lancement de JavaFX,
 * pour ne pas rater l'événement qui a provoqué le démarrage.
 */
public final class IntegrationMac {

    private IntegrationMac() {}

    public static void installer() {
        if (!Desktop.isDesktopSupported()) {
            return;
        }
        Desktop bureau = Desktop.getDesktop();

        if (bureau.isSupported(Desktop.Action.APP_OPEN_URI)) {
            bureau.setOpenURIHandler(evenement ->
                    CanalSysteme.recevoir(List.of(evenement.getURI().toString())));
        }
        if (bureau.isSupported(Desktop.Action.APP_OPEN_FILE)) {
            bureau.setOpenFileHandler(evenement ->
                    CanalSysteme.recevoir(evenement.getFiles().stream().map(File::getAbsolutePath).toList()));
        }
        if (bureau.isSupported(Desktop.Action.APP_EVENT_REOPENED)) {
            // Clic sur l'icône du Dock alors que la fenêtre est cachée : on la réaffiche
            bureau.addAppEventListener((AppReopenedListener) evenement -> CanalSysteme.recevoir(List.of()));
        }
        if (bureau.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            // Cmd+Q ou « Quitter » dans le Dock : on annule l'arrêt brutal du système
            // et on demande à Flux de s'arrêter proprement (sauvegarde des téléchargements).
            bureau.setQuitHandler((evenement, reponse) -> {
                reponse.cancelQuit();
                CanalSysteme.demanderFermeture();
            });
        }
    }
}
