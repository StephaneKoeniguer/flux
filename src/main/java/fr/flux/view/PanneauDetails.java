package fr.flux.view;

import atlantafx.base.theme.Styles;
import fr.flux.model.Torrent;
import fr.flux.moteur.DetailsTorrent;
import fr.flux.moteur.MoteurTorrent;
import fr.flux.util.Format;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.control.cell.ProgressBarTableCell;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Le panneau sous la liste : les détails du torrent sélectionné, en quatre onglets.
 * <p>
 * Toutes les secondes, il demande les détails au moteur sur un thread de travail (l'appel à
 * libtorrent est synchrone), puis applique le résultat sur le thread JavaFX.
 */
public class PanneauDetails extends StackPane {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withLocale(Locale.FRANCE).withZone(ZoneId.systemDefault());

    private final MoteurTorrent moteur;
    private final ExecutorService lecteur = Executors.newSingleThreadExecutor(tache -> {
        Thread fil = new Thread(tache, "details-torrent");
        fil.setDaemon(true);   // n'empêche pas l'application de s'arrêter
        return fil;
    });

    private final TabPane onglets = new TabPane();
    private final Label aucun = new Label("Sélectionne un torrent pour voir ses détails.");

    // Onglet Général
    private final Map<String, Label> valeurs = new HashMap<>();

    // Onglet Fichiers
    private final ObservableList<LigneFichier> fichiers = FXCollections.observableArrayList();
    private final Label fichiersVides = new Label("Les fichiers apparaîtront dès que les infos du torrent seront reçues.");
    private boolean synchronisation;   // true pendant qu'on recopie l'état du moteur dans les lignes

    // Onglets Pairs et Trackers
    private final ObservableList<DetailsTorrent.Pair> pairs = FXCollections.observableArrayList();
    private final ObservableList<String> trackers = FXCollections.observableArrayList();

    private String idAffiche;
    private boolean lectureEnCours;

    public PanneauDetails(MoteurTorrent moteur) {
        this.moteur = moteur;
        getStyleClass().add("panneau-details");

        onglets.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        onglets.getTabs().setAll(
                new Tab("Général", creerGeneral()),
                new Tab("Fichiers", creerFichiers()),
                new Tab("Pairs", creerPairs()),
                new Tab("Trackers", creerTrackers()));

        aucun.getStyleClass().add(Styles.TEXT_MUTED);
        getChildren().addAll(onglets, aucun);
        afficher(null);

        Timeline horloge = new Timeline(new KeyFrame(Duration.seconds(1), e -> rafraichir()));
        horloge.setCycleCount(Animation.INDEFINITE);
        horloge.play();
    }

    /** Affiche les détails de ce torrent, ou rien si null. */
    public void afficher(Torrent torrent) {
        String id = torrent == null ? null : torrent.getId();
        if (id != null && id.equals(idAffiche)) {
            return;
        }
        idAffiche = id;
        fichiers.clear();
        pairs.clear();
        trackers.clear();
        valeurs.values().forEach(label -> label.setText(""));
        onglets.setVisible(id != null);
        aucun.setVisible(id == null);
        rafraichir();
    }

    // ------------------------------------------------------------------ rafraîchissement

    private void rafraichir() {
        String id = idAffiche;
        if (id == null || lectureEnCours || getScene() == null
                || getScene().getWindow() == null || !getScene().getWindow().isShowing()) {
            return;   // rien à afficher, une lecture déjà en route, ou fenêtre cachée
        }
        lectureEnCours = true;
        CompletableFuture
                .supplyAsync(() -> moteur.details(id), lecteur)          // sur le thread de travail
                .whenComplete((resultat, erreur) -> Platform.runLater(() -> {   // retour sur le thread JavaFX
                    lectureEnCours = false;
                    if (erreur == null && id.equals(idAffiche)) {
                        resultat.ifPresent(this::appliquer);
                    }
                }));
    }

    private void appliquer(DetailsTorrent details) {
        valeur("Nom").setText(details.nom());
        valeur("Dossier").setText(details.dossier());
        valeur("Taille").setText(details.taille() > 0 ? Format.octets(details.taille()) : "inconnue");
        valeur("Reçu").setText(Format.octets(details.recu()));
        valeur("Envoyé").setText(Format.octets(details.envoye()));
        valeur("Ratio").setText(String.format("%.2f", details.ratio()));
        valeur("Ajouté le").setText(date(details.ajoutLe()));
        valeur("Terminé le").setText(details.termineLe() > 0 ? date(details.termineLe()) : "pas encore");
        valeur("Identifiant").setText(details.id());
        valeur("Créé avec").setText(details.createur());
        valeur("Créé le").setText(date(details.creeLe()));
        valeur("Commentaire").setText(details.commentaire());

        appliquerFichiers(details.fichiers());
        pairs.setAll(details.pairs());
        if (!trackers.equals(details.trackers())) {
            trackers.setAll(details.trackers());
        }
    }

    private void appliquerFichiers(List<DetailsTorrent.Fichier> recus) {
        synchronisation = true;
        try {
            if (fichiers.size() != recus.size()) {
                // Premier affichage, ou infos d'un magnet tout juste reçues : on (re)crée les lignes
                fichiers.setAll(recus.stream().map(this::creerLigne).toList());
            } else {
                for (int i = 0; i < recus.size(); i++) {
                    fichiers.get(i).mettreAJour(recus.get(i));
                }
            }
        } finally {
            synchronisation = false;
        }
        fichiersVides.setVisible(fichiers.isEmpty());
    }

    private LigneFichier creerLigne(DetailsTorrent.Fichier fichier) {
        LigneFichier ligne = new LigneFichier(fichier);
        // Quand l'utilisateur coche ou décoche, on prévient le moteur. Mais pas quand c'est nous qui
        // recopions l'état du moteur : sinon chaque rafraîchissement renverrait l'ordre au moteur.
        ligne.telechargerProperty().addListener((obs, avant, maintenant) -> {
            if (!synchronisation && idAffiche != null) {
                moteur.choisirFichier(idAffiche, ligne.getIndex(), maintenant);
            }
        });
        return ligne;
    }

    // ------------------------------------------------------------------ construction des onglets

    private GridPane creerGeneral() {
        GridPane grille = new GridPane();
        grille.setHgap(16);
        grille.setVgap(6);
        grille.setPadding(new Insets(12));
        String[] champs = {"Nom", "Dossier", "Taille", "Reçu", "Envoyé", "Ratio", "Ajouté le", "Terminé le",
                "Identifiant", "Créé avec", "Créé le", "Commentaire"};
        for (int i = 0; i < champs.length; i++) {
            Label titre = new Label(champs[i]);
            titre.getStyleClass().add(Styles.TEXT_MUTED);
            Label valeur = new Label();
            valeur.setWrapText(true);
            valeurs.put(champs[i], valeur);
            // Deux colonnes de champs pour profiter de la largeur
            int colonne = i < 6 ? 0 : 2;
            int ligne = i % 6;
            grille.add(titre, colonne, ligne);
            grille.add(valeur, colonne + 1, ligne);
        }
        return grille;
    }

    private BorderPane creerFichiers() {
        TableView<LigneFichier> table = new TableView<>(fichiers);
        table.setEditable(true);   // nécessaire pour que les cases à cocher soient cliquables

        TableColumn<LigneFichier, Boolean> choisi = new TableColumn<>();
        choisi.setCellValueFactory(cellule -> cellule.getValue().telechargerProperty());
        choisi.setCellFactory(CheckBoxTableCell.forTableColumn(choisi));
        choisi.setEditable(true);
        choisi.setSortable(false);
        choisi.setMinWidth(36);
        choisi.setMaxWidth(36);

        TableColumn<LigneFichier, String> chemin = new TableColumn<>("Fichier");
        chemin.setCellValueFactory(cellule -> new ReadOnlyStringWrapper(cellule.getValue().getChemin()));
        chemin.setPrefWidth(420);

        TableColumn<LigneFichier, Number> taille = new TableColumn<>("Taille");
        taille.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getTaille()));
        taille.setCellFactory(colonne -> new CelluleFormatee<>(Format::octets));
        taille.getStyleClass().add("nombre");

        TableColumn<LigneFichier, Double> progression = new TableColumn<>("Progression");
        progression.setCellValueFactory(cellule -> cellule.getValue().progressionProperty().asObject());
        progression.setCellFactory(ProgressBarTableCell.forTableColumn());
        progression.setPrefWidth(160);

        table.getColumns().setAll(List.of(choisi, chemin, taille, progression));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(fichiersVides);

        Button tout = new Button("Tout télécharger");
        tout.setOnAction(e -> choisirTout(true));
        Button rien = new Button("Ne rien télécharger");
        rien.setOnAction(e -> choisirTout(false));
        Label aide = new Label("Décoche un fichier pour ne pas le télécharger.");
        aide.getStyleClass().add(Styles.TEXT_MUTED);
        HBox barre = new HBox(8, tout, rien, aide);
        barre.setAlignment(Pos.CENTER_LEFT);
        barre.setPadding(new Insets(8));

        BorderPane panneau = new BorderPane(table);
        panneau.setBottom(barre);
        return panneau;
    }

    private void choisirTout(boolean telecharger) {
        if (idAffiche == null) {
            return;
        }
        moteur.choisirTousLesFichiers(idAffiche, telecharger);
        synchronisation = true;
        fichiers.forEach(ligne -> ligne.telechargerProperty().set(telecharger));   // retour visuel immédiat
        synchronisation = false;
    }

    private TableView<DetailsTorrent.Pair> creerPairs() {
        TableView<DetailsTorrent.Pair> table = new TableView<>(pairs);

        TableColumn<DetailsTorrent.Pair, String> adresse = new TableColumn<>("Adresse");
        adresse.setCellValueFactory(cellule -> new ReadOnlyStringWrapper(cellule.getValue().adresse()));
        TableColumn<DetailsTorrent.Pair, String> client = new TableColumn<>("Logiciel");
        client.setCellValueFactory(cellule -> new ReadOnlyStringWrapper(cellule.getValue().client()));
        TableColumn<DetailsTorrent.Pair, Double> progression = new TableColumn<>("A déjà");
        progression.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().progression()));
        progression.setCellFactory(ProgressBarTableCell.forTableColumn());
        TableColumn<DetailsTorrent.Pair, Number> recu = new TableColumn<>("Reçu de lui");
        recu.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().vitesseDescendante()));
        recu.setCellFactory(colonne -> new CelluleFormatee<>(v -> v == 0 ? "" : Format.octets(v) + "/s"));
        recu.getStyleClass().add("nombre");
        TableColumn<DetailsTorrent.Pair, Number> envoye = new TableColumn<>("Envoyé à lui");
        envoye.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().vitesseMontante()));
        envoye.setCellFactory(colonne -> new CelluleFormatee<>(v -> v == 0 ? "" : Format.octets(v) + "/s"));
        envoye.getStyleClass().add("nombre");

        table.getColumns().setAll(List.of(adresse, client, progression, recu, envoye));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(new Label("Aucun pair connecté pour l'instant."));
        return table;
    }

    private ListView<String> creerTrackers() {
        ListView<String> liste = new ListView<>(trackers);
        liste.setPlaceholder(new Label("Aucun tracker : ce torrent trouve ses pairs par le réseau DHT."));
        return liste;
    }

    // ------------------------------------------------------------------ outils

    private Label valeur(String champ) {
        return valeurs.get(champ);
    }

    private static String date(long secondes) {
        return secondes > 0 ? DATE.format(Instant.ofEpochSecond(secondes)) : "";
    }
}
