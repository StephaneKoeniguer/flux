package fr.flux.view;

import fr.flux.moteur.DetailsTorrent;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleLongProperty;

/**
 * Une ligne de l'onglet Fichiers. Comme {@link fr.flux.model.Torrent}, elle est mise à jour sur place
 * à chaque rafraîchissement, au lieu d'être recréée : la table ne clignote pas et la case à cocher
 * garde son état.
 */
final class LigneFichier {

    private final int index;
    private final String chemin;
    private final long taille;
    private final LongProperty recu = new SimpleLongProperty();
    private final DoubleProperty progression = new SimpleDoubleProperty();
    private final BooleanProperty telecharger = new SimpleBooleanProperty();

    LigneFichier(DetailsTorrent.Fichier fichier) {
        this.index = fichier.index();
        this.chemin = fichier.chemin();
        this.taille = fichier.taille();
        mettreAJour(fichier);
    }

    void mettreAJour(DetailsTorrent.Fichier fichier) {
        recu.set(fichier.recu());
        progression.set(fichier.progression());
        telecharger.set(fichier.telecharger());
    }

    int getIndex() { return index; }
    String getChemin() { return chemin; }
    long getTaille() { return taille; }
    LongProperty recuProperty() { return recu; }
    DoubleProperty progressionProperty() { return progression; }
    BooleanProperty telechargerProperty() { return telecharger; }
}
