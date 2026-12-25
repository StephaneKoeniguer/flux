package fr.flux.view;

import atlantafx.base.theme.Styles;
import fr.flux.reglages.Reglages;
import fr.flux.systeme.AssociationLiens;
import fr.flux.util.Systeme;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;

/** La fenêtre des réglages. Elle ne change rien elle-même : elle renvoie les nouveaux réglages. */
public final class DialogueReglages {

    private DialogueReglages() { }

    /** @return les nouveaux réglages, ou vide si l'utilisateur a annulé */
    public static Optional<Reglages> demander(Window proprietaire, Reglages actuels, boolean barreDisponible) {
        Dialog<Reglages> dialogue = new Dialog<>();
        dialogue.initOwner(proprietaire);
        dialogue.setTitle("Réglages");
        dialogue.setHeaderText("Réglages de Flux");

        // --- Dossier de téléchargement
        TextField dossier = new TextField(actuels.dossierTelechargements().toString());
        dossier.setEditable(false);
        HBox.setHgrow(dossier, Priority.ALWAYS);
        Button choisir = new Button("Choisir…");
        choisir.setOnAction(e -> {
            DirectoryChooser selecteur = new DirectoryChooser();
            selecteur.setTitle("Dossier de téléchargement");
            File actuel = new File(dossier.getText());
            if (actuel.isDirectory()) {
                selecteur.setInitialDirectory(actuel);
            }
            File choix = selecteur.showDialog(dialogue.getDialogPane().getScene().getWindow());
            if (choix != null) {
                dossier.setText(choix.getAbsolutePath());
            }
        });
        HBox ligneDossier = new HBox(8, dossier, choisir);

        // --- Vitesses et file d'attente
        Spinner<Integer> descendante = compteur(0, 1_000_000, actuels.limiteDescendante(), 100);
        Spinner<Integer> montante = compteur(0, 1_000_000, actuels.limiteMontante(), 50);
        Spinner<Integer> simultanes = compteur(1, Reglages.MAX_SIMULTANES, actuels.telechargementsSimultanes(), 1);

        // --- Comportement
        CheckBox garder = new CheckBox(Systeme.ACTUEL == Systeme.MAC
                ? "Fermer la fenêtre laisse Flux tourner dans la barre des menus"
                : "Fermer la fenêtre laisse Flux tourner dans la zone de notification");
        garder.setSelected(actuels.garderDansBarre() && barreDisponible);
        garder.setDisable(!barreDisponible);

        CheckBox sombre = new CheckBox("Thème sombre");
        sombre.setSelected(actuels.themeSombre());

        GridPane grille = new GridPane();
        grille.setHgap(12);
        grille.setVgap(10);
        grille.setPadding(new Insets(8, 0, 0, 0));
        int ligne = 0;
        grille.addRow(ligne++, new Label("Dossier de téléchargement"), ligneDossier);
        grille.addRow(ligne++, new Label("Vitesse de téléchargement max."), avecUnite(descendante, "Ko/s  (0 = sans limite)"));
        grille.addRow(ligne++, new Label("Vitesse d'envoi max."), avecUnite(montante, "Ko/s  (0 = sans limite)"));
        grille.addRow(ligne++, new Label("Téléchargements simultanés"), avecUnite(simultanes, "les suivants attendent leur tour"));
        grille.add(new Separator(), 0, ligne++, 2, 1);
        grille.add(garder, 0, ligne++, 2, 1);
        grille.add(sombre, 0, ligne++, 2, 1);

        if (AssociationLiens.possible()) {
            Label resultat = new Label();
            resultat.getStyleClass().add(Styles.TEXT_MUTED);
            Button associer = new Button("Ouvrir les liens magnet avec Flux");
            associer.setOnAction(e -> {
                associer.setDisable(true);
                // Lancer des commandes système peut prendre un instant : hors du thread JavaFX
                Thread fil = new Thread(() -> {
                    String message;
                    try {
                        AssociationLiens.associer();
                        message = "C'est fait. Si le navigateur propose encore une autre application, choisis Flux une fois.";
                    } catch (Exception ex) {
                        message = "Échec : " + ex.getMessage();
                    }
                    String texte = message;
                    Platform.runLater(() -> {
                        resultat.setText(texte);
                        associer.setDisable(false);
                    });
                }, "association-liens");
                fil.setDaemon(true);
                fil.start();
            });
            grille.add(new Separator(), 0, ligne++, 2, 1);
            grille.add(new HBox(12, associer, resultat), 0, ligne, 2, 1);
        }

        ButtonType enregistrer = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialogue.getDialogPane().getButtonTypes().setAll(ButtonType.CANCEL, enregistrer);
        dialogue.getDialogPane().setContent(grille);
        dialogue.getDialogPane().setPrefWidth(680);

        dialogue.setResultConverter(bouton -> {
            if (bouton != enregistrer) {
                return null;
            }
            return new Reglages(
                    Path.of(dossier.getText()),
                    valeur(descendante),
                    valeur(montante),
                    valeur(simultanes),
                    garder.isSelected(),
                    sombre.isSelected());
        });
        return dialogue.showAndWait();
    }

    private static Spinner<Integer> compteur(int min, int max, int valeur, int pas) {
        Spinner<Integer> compteur = new Spinner<>(min, max, Math.clamp(valeur, min, max), pas);
        compteur.setEditable(true);
        compteur.setPrefWidth(130);
        // Un Spinner éditable ne prend en compte la saisie qu'à l'appui sur Entrée :
        // on la valide aussi quand le champ perd le focus.
        compteur.focusedProperty().addListener((obs, avant, maintenant) -> {
            if (!maintenant) {
                valeur(compteur);
            }
        });
        return compteur;
    }

    /** La valeur du compteur, en tenant compte d'un nombre tapé au clavier mais pas encore validé. */
    private static int valeur(Spinner<Integer> compteur) {
        try {
            compteur.getValueFactory().setValue(Integer.parseInt(compteur.getEditor().getText().strip()));
        } catch (NumberFormatException e) {
            compteur.getEditor().setText(String.valueOf(compteur.getValue()));
        }
        return compteur.getValue();
    }

    private static HBox avecUnite(Spinner<Integer> compteur, String unite) {
        Label texte = new Label(unite);
        texte.getStyleClass().add(Styles.TEXT_MUTED);
        HBox boite = new HBox(8, compteur, texte);
        boite.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return boite;
    }
}
