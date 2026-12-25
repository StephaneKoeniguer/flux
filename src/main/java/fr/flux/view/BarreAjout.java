package fr.flux.view;

import atlantafx.base.theme.Styles;
import fr.flux.moteur.MoteurTorrent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** La barre du haut : ajouter un torrent (lien magnet ou fichier) et ouvrir les réglages. */
public class BarreAjout extends HBox {

    private final TextField champLien = new TextField();
    private final MoteurTorrent moteur;
    private final Consumer<String> messager;
    private File dernierDossier;

    /**
     * @param messager       où afficher les messages pour l'utilisateur (la barre d'état, par exemple)
     * @param ouvrirReglages ce que fait le bouton Réglages
     */
    public BarreAjout(MoteurTorrent moteur, Consumer<String> messager, Runnable ouvrirReglages) {
        super(8);
        this.moteur = moteur;
        this.messager = messager;

        champLien.setPromptText("Colle un lien magnet");
        champLien.textProperty().addListener((obs, ancien, nouveau) ->
                champLien.pseudoClassStateChanged(Styles.STATE_DANGER, false));
        HBox.setHgrow(champLien, Priority.ALWAYS);

        Button boutonAjouter = new Button("Ajouter");
        boutonAjouter.setDefaultButton(true);
        boutonAjouter.setOnAction(event -> ajouterLien());

        Button boutonOuvrir = new Button("Ouvrir un .torrent", new FontIcon(Feather.FOLDER));
        boutonOuvrir.setOnAction(event -> choisirFichiers());

        Button boutonReglages = new Button(null, new FontIcon(Feather.SETTINGS));
        boutonReglages.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT);
        boutonReglages.setTooltip(new Tooltip("Réglages"));
        boutonReglages.setOnAction(event -> ouvrirReglages.run());

        getChildren().addAll(champLien, boutonAjouter, boutonOuvrir, boutonReglages);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(8, 12, 8, 12));
        getStyleClass().add("barre-ajout");
    }

    private void ajouterLien() {
        if (ajouterMagnet(champLien.getText())) {
            champLien.clear();
        } else {
            champLien.pseudoClassStateChanged(Styles.STATE_DANGER, true);
        }
    }

    /**
     * Ajoute un lien magnet et affiche le résultat. Publique : le glisser-déposer et les liens
     * reçus du système s'en servent aussi.
     *
     * @return true si le lien a été accepté
     */
    public boolean ajouterMagnet(String texte) {
        String lien = texte.strip();
        if (!lien.startsWith("magnet:?")) {
            messager.accept("Ce n'est pas un lien magnet valide");
            return false;
        }
        try {
            moteur.ajouterMagnet(lien);
            messager.accept("Torrent ajouté");
            return true;
        } catch (IllegalArgumentException e) {
            messager.accept("Ajout impossible : " + e.getMessage());
            return false;
        }
    }

    private void choisirFichiers() {
        FileChooser selecteur = new FileChooser();
        selecteur.setTitle("Ouvrir des fichiers .torrent");
        selecteur.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichiers torrent", "*.torrent"));
        if (dernierDossier != null && dernierDossier.isDirectory()) {
            selecteur.setInitialDirectory(dernierDossier);
        }

        List<File> fichiers = selecteur.showOpenMultipleDialog(getScene().getWindow());
        if (fichiers != null) {          // null si l'utilisateur a annulé
            dernierDossier = fichiers.get(0).getParentFile();
            ajouterFichiers(fichiers);
        }
    }

    /** Ajoute des fichiers .torrent et affiche un bilan. Publique : le glisser-déposer s'en sert aussi. */
    public void ajouterFichiers(List<File> fichiers) {
        int ajoutes = 0;
        List<String> invalides = new ArrayList<>();
        for (File fichier : fichiers) {
            try {
                moteur.ajouterFichier(fichier);
                ajoutes++;
            } catch (IllegalArgumentException e) {
                invalides.add(fichier.getName());
            }
        }

        if (invalides.isEmpty()) {
            messager.accept(ajoutes == 1 ? "Torrent ajouté" : ajoutes + " torrents ajoutés");
        } else {
            messager.accept("Fichier(s) invalide(s) : " + String.join(", ", invalides));
        }
    }
}
