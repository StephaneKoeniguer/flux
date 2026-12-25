package fr.flux.view;

import fr.flux.model.ListeTorrents;
import fr.flux.util.Format;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

public class BarreEtat extends HBox {

    private static final String REPOS = "Prêt";

    private final Label message = new Label(REPOS);
    // Un message s'efface tout seul au bout de quelques secondes
    private final PauseTransition effacement = new PauseTransition(Duration.seconds(8));

    public BarreEtat(ListeTorrents liste) {
        super(8);   // appelle le constructeur de HBox : 8 px entre les enfants

        Label descendant = new Label();
        descendant.textProperty().bind(Bindings.createStringBinding(
                () -> "↓ " + Format.octets(liste.getDebitDescendant()) + "/s",
                liste.debitDescendantProperty()));

        Label montant = new Label();
        montant.textProperty().bind(Bindings.createStringBinding(
                () -> "↑ " + Format.octets(liste.getDebitMontant()) + "/s",
                liste.debitMontantProperty()));

        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);

        getChildren().addAll(message, espace, descendant, montant);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("barre-etat");
        effacement.setOnFinished(e -> message.setText(REPOS));
    }

    public void afficher(String texte) {
        message.setText(texte);
        effacement.playFromStart();
    }
}
