package fr.flux.view;

import fr.flux.model.ListeTorrents;
import fr.flux.moteur.MoteurTorrent;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** La fenêtre principale : assemble les composants et relie la liste au moteur. */
public class MainView extends BorderPane {

    private static final PseudoClass DEPOT = PseudoClass.getPseudoClass("depot");

    private final BarreAjout barreAjout;
    private final BarreEtat barreEtat;

    public MainView(MoteurTorrent moteur, Runnable ouvrirReglages) {
        ListeTorrents liste = new ListeTorrents();
        barreEtat = new BarreEtat(liste);
        barreAjout = new BarreAjout(moteur, barreEtat::afficher, ouvrirReglages);

        setTop(barreAjout);
        setCenter(new TableTorrents(liste, moteur, barreEtat::afficher));
        setBottom(barreEtat);
        getStyleClass().add("fenetre");

        accepterLeDepot();

        // Le moteur parle depuis son propre thread : on repasse sur le thread JavaFX
        moteur.surMiseAJour(etats -> Platform.runLater(() -> liste.appliquer(etats)));
        moteur.surSuppression(id -> Platform.runLater(() -> liste.retirer(id)));
    }

    public void afficherMessage(String message) {
        barreEtat.afficher(message);
    }

    /**
     * Traite des arguments venus du système : liens magnet et chemins de fichiers .torrent
     * (lien cliqué dans le navigateur, fichier ouvert depuis le Finder, Flux relancé…).
     */
    public void recevoir(List<String> arguments) {
        List<File> fichiers = new ArrayList<>();
        for (String argument : arguments) {
            if (argument.startsWith("magnet:")) {
                barreAjout.ajouterMagnet(argument);
            } else if (argument.toLowerCase(Locale.ROOT).endsWith(".torrent")) {
                File fichier = new File(argument);
                if (fichier.isFile()) {
                    fichiers.add(fichier);
                }
            }
        }
        if (!fichiers.isEmpty()) {
            barreAjout.ajouterFichiers(fichiers);
        }
    }

    private void accepterLeDepot() {
        // 1. Pendant le survol : on dit si on accepte ce qu'on nous apporte
        setOnDragOver(event -> {
            if (contientDuTorrent(event)) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        // 2. Retour visuel quand on entre ou sort de la fenêtre
        setOnDragEntered(event -> {
            if (contientDuTorrent(event)) {
                pseudoClassStateChanged(DEPOT, true);
            }
        });
        setOnDragExited(event -> pseudoClassStateChanged(DEPOT, false));

        // 3. Le lâcher
        setOnDragDropped(event -> {
            Dragboard contenu = event.getDragboard();
            List<File> fichiers = fichiersTorrent(contenu);
            String magnet = magnet(contenu);
            if (!fichiers.isEmpty()) {
                barreAjout.ajouterFichiers(fichiers);
            }
            if (magnet != null) {
                barreAjout.ajouterMagnet(magnet);
            }
            event.setDropCompleted(!fichiers.isEmpty() || magnet != null);
            event.consume();
        });
    }

    private static boolean contientDuTorrent(DragEvent event) {
        return !fichiersTorrent(event.getDragboard()).isEmpty() || magnet(event.getDragboard()) != null;
    }

    /** Les fichiers .torrent contenus dans ce qu'on glisse (une liste vide s'il n'y en a pas). */
    private static List<File> fichiersTorrent(Dragboard contenu) {
        if (!contenu.hasFiles()) {
            return List.of();
        }
        return contenu.getFiles().stream()
                .filter(fichier -> fichier.getName().toLowerCase(Locale.ROOT).endsWith(".torrent"))
                .toList();
    }

    /** Un lien magnet glissé depuis un navigateur (sous forme de lien ou de texte), ou null. */
    private static String magnet(Dragboard contenu) {
        String texte = contenu.hasUrl() ? contenu.getUrl() : contenu.hasString() ? contenu.getString() : null;
        if (texte == null) {
            return null;
        }
        texte = texte.strip();
        return texte.startsWith("magnet:?") ? texte : null;
    }
}
