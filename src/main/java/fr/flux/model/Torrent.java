package fr.flux.model;

import fr.flux.moteur.EtatTorrent;
import fr.flux.moteur.Statut;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.nio.file.Path;

/** Un torrent tel que l'interface l'affiche. À modifier uniquement sur le thread JavaFX. */
public class Torrent {

    private final String id;
    private final StringProperty nom = new SimpleStringProperty();
    private final LongProperty taille = new SimpleLongProperty();
    private final LongProperty aTelecharger = new SimpleLongProperty();
    private final DoubleProperty progression = new SimpleDoubleProperty();
    private final ObjectProperty<Statut> statut = new SimpleObjectProperty<>(Statut.TELECHARGEMENT);
    private final LongProperty vitesse = new SimpleLongProperty();
    private final LongProperty vitesseMontante = new SimpleLongProperty();
    private final IntegerProperty pairs = new SimpleIntegerProperty();
    private final LongProperty restant = new SimpleLongProperty(-1);
    private String dossier = "";

    public Torrent(String id) {
        this.id = id;
    }

    public void mettreAJour(EtatTorrent etat) {
        nom.set(etat.nom());
        taille.set(etat.taille());
        aTelecharger.set(etat.aTelecharger());
        progression.set(etat.progression());
        statut.set(etat.statut());
        vitesse.set(etat.vitesseDescendante());
        vitesseMontante.set(etat.vitesseMontante());
        pairs.set(etat.pairs());
        restant.set(etat.restant());
        if (!etat.dossier().isEmpty()) {
            dossier = etat.dossier();
        }
    }

    public String getId() { return id; }

    public String getNom() { return nom.get(); }
    public StringProperty nomProperty() { return nom; }

    public long getTaille() { return taille.get(); }
    public LongProperty tailleProperty() { return taille; }

    public long getATelecharger() { return aTelecharger.get(); }
    public LongProperty aTelechargerProperty() { return aTelecharger; }

    public double getProgression() { return progression.get(); }
    public DoubleProperty progressionProperty() { return progression; }

    public Statut getStatut() { return statut.get(); }
    public ObjectProperty<Statut> statutProperty() { return statut; }

    public long getVitesse() { return vitesse.get(); }
    public LongProperty vitesseProperty() { return vitesse; }

    public long getVitesseMontante() { return vitesseMontante.get(); }
    public LongProperty vitesseMontanteProperty() { return vitesseMontante; }

    public int getPairs() { return pairs.get(); }
    public IntegerProperty pairsProperty() { return pairs; }

    public long getRestant() { return restant.get(); }
    public LongProperty restantProperty() { return restant; }

    /** L'emplacement du torrent sur le disque (son dossier ou son fichier unique), s'il est connu. */
    public Path getEmplacement() {
        return dossier.isEmpty() ? null : Path.of(dossier, getNom());
    }
}
