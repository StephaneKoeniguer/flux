package fr.flux;

import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import fr.flux.moteur.MoteurTorrent;
import fr.flux.reglages.FichierReglages;
import fr.flux.reglages.Reglages;
import fr.flux.systeme.BarreSysteme;
import fr.flux.systeme.CanalSysteme;
import fr.flux.systeme.InstanceUnique;
import fr.flux.util.Dossiers;
import fr.flux.util.Systeme;
import fr.flux.view.DialogueReglages;
import fr.flux.view.MainView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * L'application JavaFX : assemble le moteur, la fenêtre et l'intégration au système.
 * Le point d'entrée du programme est {@link Lanceur}, qui prépare le terrain avant de lancer JavaFX.
 */
public class App extends Application {

    /** Ouverte par le Lanceur, fermée à l'arrêt. */
    static InstanceUnique instanceUnique;

    private final Path donnees = Dossiers.donnees();
    private final FichierReglages fichierReglages = new FichierReglages(donnees);
    private final AtomicBoolean arretEnCours = new AtomicBoolean();

    private Reglages reglages;
    private MoteurTorrent moteur;
    private Stage fenetre;
    private MainView vue;
    private BarreSysteme barre;
    private boolean prevenuArrierePlan;

    @Override
    public void init() {
        // Initialisation hors interface : init() s'exécute avant start(), sur un autre thread
        reglages = fichierReglages.charger();
        moteur = new MoteurTorrent(reglages.dossierTelechargements(), donnees);
        moteur.demarrer();
        appliquerAuMoteur(reglages);
    }

    @Override
    public void start(Stage stage) {
        fenetre = stage;
        // C'est Flux qui décide quand il s'arrête : fermer la fenêtre peut le laisser en arrière-plan
        Platform.setImplicitExit(false);

        appliquerTheme(reglages.themeSombre());
        vue = new MainView(moteur, this::ouvrirReglages);

        Scene scene = new Scene(vue, 1100, 700);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Flux");
        stage.setMinWidth(760);
        stage.setMinHeight(400);
        for (int taille : new int[]{16, 32, 64, 128, 256}) {
            try (InputStream image = getClass().getResourceAsStream("icones/fenetre-" + taille + ".png")) {
                if (image != null) {
                    stage.getIcons().add(new Image(image));
                }
            } catch (IOException e) {
                // une icône manquante n'empêche pas de démarrer
            }
        }
        stage.setOnCloseRequest(evenement -> {
            evenement.consume();   // on gère la fermeture nous-mêmes
            fermerFenetre();
        });
        stage.show();

        if (BarreSysteme.disponible()) {
            barre = new BarreSysteme();
            // Les actions de la barre arrivent sur le thread AWT : on repasse sur le thread JavaFX
            barre.installer(() -> Platform.runLater(this::afficher), () -> Platform.runLater(this::quitter));
        }

        moteur.surFin(nom -> Platform.runLater(() -> {
            vue.afficherMessage("Terminé : " + nom);
            if (barre != null) {
                barre.notifier("Téléchargement terminé", nom);
            }
        }));

        // Liens magnet et fichiers .torrent envoyés par le système (y compris ceux reçus avant
        // que la fenêtre existe : ils attendaient dans le canal)
        CanalSysteme.connecter(
                arguments -> Platform.runLater(() -> {
                    afficher();
                    vue.recevoir(arguments);
                }),
                () -> Platform.runLater(this::quitter));
    }

    @Override
    public void stop() {
        moteur.arreter();   // sauvegarde l'état de chaque torrent pour le prochain lancement
        if (barre != null) {
            barre.retirer();
        }
        if (instanceUnique != null) {
            instanceUnique.close();
        }
        // AWT (utilisé par l'icône de barre système) garde ses propres threads en vie :
        // on termine explicitement le programme, une fois stop() terminé.
        new Thread(() -> System.exit(0), "fin").start();
    }

    // ------------------------------------------------------------------ fenêtre

    private void fermerFenetre() {
        if (barre != null && reglages.garderDansBarre()) {
            fenetre.hide();
            if (!prevenuArrierePlan) {
                prevenuArrierePlan = true;
                barre.notifier("Flux continue en arrière-plan",
                        Systeme.ACTUEL == Systeme.MAC
                                ? "Les téléchargements continuent. Flux est dans la barre des menus."
                                : "Les téléchargements continuent. Flux est dans la zone de notification.");
            }
        } else {
            quitter();
        }
    }

    private void afficher() {
        if (fenetre.isIconified()) {
            fenetre.setIconified(false);
        }
        fenetre.show();
        fenetre.toFront();
        fenetre.requestFocus();
    }

    private void quitter() {
        if (arretEnCours.compareAndSet(false, true)) {
            fenetre.hide();
            Platform.exit();   // appelle stop()
        }
    }

    // ------------------------------------------------------------------ réglages

    private void ouvrirReglages() {
        DialogueReglages.demander(fenetre, reglages, barre != null).ifPresent(nouveaux -> {
            boolean dossierChange = !nouveaux.dossierTelechargements().equals(reglages.dossierTelechargements());
            reglages = nouveaux;
            appliquerAuMoteur(nouveaux);
            appliquerTheme(nouveaux.themeSombre());
            try {
                fichierReglages.enregistrer(nouveaux);
                vue.afficherMessage(dossierChange
                        ? "Réglages enregistrés. Le nouveau dossier vaut pour les prochains torrents."
                        : "Réglages enregistrés");
            } catch (IOException e) {
                vue.afficherMessage("Réglages appliqués, mais pas enregistrés : " + e.getMessage());
            }
        });
    }

    private void appliquerAuMoteur(Reglages r) {
        moteur.changerDossier(r.dossierTelechargements());
        moteur.appliquerLimites(r.limiteDescendante(), r.limiteMontante(), r.telechargementsSimultanes());
    }

    private static void appliquerTheme(boolean sombre) {
        Application.setUserAgentStylesheet(sombre
                ? new NordDark().getUserAgentStylesheet()
                : new NordLight().getUserAgentStylesheet());
    }
}
