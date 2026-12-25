package fr.flux.moteur;

/**
 * Photo de l'état d'un torrent à un instant donné. Immuable : on peut la passer d'un thread à l'autre
 * sans risque.
 *
 * @param dossier le dossier dans lequel le torrent enregistre ses fichiers (vide s'il est inconnu)
 * @param restant temps restant estimé en secondes, -1 s'il est inconnu
 */
public record EtatTorrent(
        String id,
        String nom,
        long taille,
        double progression,
        Statut statut,
        long vitesseDescendante,
        long vitesseMontante,
        int pairs,
        String dossier,
        long restant
) {}
