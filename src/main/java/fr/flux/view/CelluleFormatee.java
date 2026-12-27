package fr.flux.view;

import javafx.scene.control.TableCell;

import java.util.function.LongFunction;

/**
 * Une cellule qui affiche un nombre après l'avoir passé dans une fonction de formatage.
 *
 * @param <S> le type des lignes de la table (Torrent, LigneFichier…) : la même cellule sert partout
 */
class CelluleFormatee<S> extends TableCell<S, Number> {

    private final LongFunction<String> formater;

    CelluleFormatee(LongFunction<String> formater) {
        this.formater = formater;
    }

    @Override
    protected void updateItem(Number valeur, boolean vide) {
        super.updateItem(valeur, vide);
        setText(vide || valeur == null ? null : formater.apply(valeur.longValue()));
    }
}
