package fr.flux.view;

import fr.flux.model.ListeTorrents;
import fr.flux.model.Torrent;
import fr.flux.moteur.MoteurTorrent;
import fr.flux.moteur.Statut;
import fr.flux.systeme.Explorateur;
import fr.flux.util.Format;
import fr.flux.util.Systeme;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.ProgressBarTableCell;
import javafx.scene.input.KeyCode;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

public class TableTorrents extends TableView<Torrent> {

    private final MoteurTorrent moteur;
    private final Consumer<String> messager;

    public TableTorrents(ListeTorrents liste, MoteurTorrent moteur, Consumer<String> messager) {
        this.moteur = moteur;
        this.messager = messager;

        // La table trie une copie triée de la liste, sans jamais modifier l'originale
        SortedList<Torrent> listeTriee = new SortedList<>(liste.getTorrents());
        listeTriee.comparatorProperty().bind(comparatorProperty());
        setItems(listeTriee);

        getColumns().setAll(creerColonnes());
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        setPlaceholder(new Label("Aucun torrent. Colle un lien magnet ci-dessus, ou glisse un fichier .torrent ici."));
        setContextMenu(creerMenu());

        // Touche Supprimer (sur Mac, la touche "delete" s'appelle BACK_SPACE)
        setOnKeyPressed(event -> {
            Torrent selection = getSelectionModel().getSelectedItem();
            if (selection != null && (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE)) {
                supprimer(selection);
            }
        });
    }

    private List<TableColumn<Torrent, ?>> creerColonnes() {
        TableColumn<Torrent, String> nom = new TableColumn<>("Nom");
        nom.setCellValueFactory(cellule -> cellule.getValue().nomProperty());
        nom.setPrefWidth(300);

        TableColumn<Torrent, Number> taille = new TableColumn<>("Taille");
        taille.setCellValueFactory(cellule -> cellule.getValue().tailleProperty());
        taille.setCellFactory(colonne -> new CelluleFormatee<>(v -> v == 0 ? "" : Format.octets(v)));
        taille.getStyleClass().add("nombre");

        TableColumn<Torrent, Number> aTelecharger = new TableColumn<>("À télécharger");
        aTelecharger.setCellValueFactory(cellule -> cellule.getValue().aTelechargerProperty());
        aTelecharger.setCellFactory(colonne -> new CelluleFormatee<>(v -> v == 0 ? "" : Format.octets(v)));
        aTelecharger.getStyleClass().add("nombre");

        TableColumn<Torrent, Double> progression = new TableColumn<>("Progression");
        progression.setCellValueFactory(cellule -> cellule.getValue().progressionProperty().asObject());
        progression.setCellFactory(ProgressBarTableCell.forTableColumn());
        progression.setPrefWidth(160);

        TableColumn<Torrent, Statut> statut = new TableColumn<>("Statut");
        statut.setCellValueFactory(cellule -> cellule.getValue().statutProperty());

        TableColumn<Torrent, Number> vitesse = new TableColumn<>("Vitesse");
        vitesse.setCellValueFactory(cellule -> cellule.getValue().vitesseProperty());
        vitesse.setCellFactory(colonne -> new CelluleFormatee<>(v -> v == 0 ? "" : Format.octets(v) + "/s"));
        vitesse.getStyleClass().add("nombre");

        TableColumn<Torrent, Number> restant = new TableColumn<>("Temps restant");
        restant.setCellValueFactory(cellule -> cellule.getValue().restantProperty());
        restant.setCellFactory(colonne -> new CelluleFormatee<>(Format::duree));
        restant.getStyleClass().add("nombre");

        TableColumn<Torrent, Number> pairs = new TableColumn<>("Pairs");
        pairs.setCellValueFactory(cellule -> cellule.getValue().pairsProperty());
        pairs.getStyleClass().add("nombre");

        TableColumn<Torrent, Statut> actions = new TableColumn<>("Actions");
        actions.setCellValueFactory(cellule -> cellule.getValue().statutProperty());
        actions.setCellFactory(colonne -> new CelluleActions(this::basculer, this::supprimer));
        actions.setSortable(false);
        actions.setReorderable(false);
        actions.setMinWidth(90);
        actions.setMaxWidth(90);

        return List.of(nom, taille, aTelecharger, progression, statut, vitesse, restant, pairs, actions);
    }

    private ContextMenu creerMenu() {
        MenuItem pause = new MenuItem("Mettre en pause");
        MenuItem reprise = new MenuItem("Reprendre");
        MenuItem montrer = new MenuItem(switch (Systeme.ACTUEL) {
            case MAC -> "Afficher dans le Finder";
            case WINDOWS -> "Afficher dans l'Explorateur";
            case LINUX -> "Ouvrir le dossier";
        });
        MenuItem suppression = new MenuItem("Supprimer…");

        pause.setOnAction(e -> moteur.mettreEnPause(getSelectionModel().getSelectedItem().getId()));
        reprise.setOnAction(e -> moteur.reprendre(getSelectionModel().getSelectedItem().getId()));
        montrer.setOnAction(e -> montrer(getSelectionModel().getSelectedItem()));
        suppression.setOnAction(e -> supprimer(getSelectionModel().getSelectedItem()));

        ContextMenu menu = new ContextMenu(pause, reprise, montrer, new SeparatorMenuItem(), suppression);
        menu.setOnShowing(e -> {
            Torrent selection = getSelectionModel().getSelectedItem();
            boolean aucune = selection == null;
            boolean relancable = !aucune && selection.getStatut().relancable();
            pause.setDisable(aucune || relancable || selection.getStatut() == Statut.TERMINE);
            reprise.setDisable(aucune || !relancable);
            montrer.setDisable(aucune || selection.getEmplacement() == null);
            suppression.setDisable(aucune);
        });
        return menu;
    }

    private void basculer(Torrent torrent) {
        if (torrent.getStatut().relancable()) {
            moteur.reprendre(torrent.getId());
        } else {
            moteur.mettreEnPause(torrent.getId());
        }
    }

    private void montrer(Torrent torrent) {
        Path emplacement = torrent.getEmplacement();
        if (emplacement == null) {
            return;
        }
        try {
            Explorateur.montrer(emplacement);
        } catch (IOException e) {
            messager.accept("Impossible d'ouvrir le dossier : " + e.getMessage());
        }
    }

    private void supprimer(Torrent torrent) {
        DialogueSuppression.demander(getScene().getWindow(), torrent.getNom())
                .ifPresent(avecFichiers -> moteur.supprimer(torrent.getId(), avecFichiers));
    }
}
