package fr.flux.moteur;

import java.util.List;

/**
 * Photo détaillée d'un torrent, pour le panneau de détails : infos générales, fichiers, pairs et
 * trackers. Immuable, comme {@link EtatTorrent} : elle est fabriquée sur un thread de travail puis
 * transmise au thread JavaFX.
 *
 * @param recu       octets reçus depuis l'ajout du torrent (toutes sessions confondues)
 * @param envoye     octets envoyés aux autres depuis l'ajout du torrent
 * @param ajoutLe    date d'ajout, en secondes depuis le 1er janvier 1970 (0 si inconnue)
 * @param termineLe  date de fin du téléchargement, même unité (0 si pas encore terminé)
 * @param creeLe     date de création du .torrent, même unité (0 si inconnue)
 * @param fichiers   vide tant que les infos d'un lien magnet ne sont pas reçues
 */
public record DetailsTorrent(
        String id,
        String nom,
        String dossier,
        long taille,
        long recu,
        long envoye,
        long ajoutLe,
        long termineLe,
        String commentaire,
        String createur,
        long creeLe,
        List<Fichier> fichiers,
        List<Pair> pairs,
        List<String> trackers) {

    /** Le ratio de partage : ce qu'on a envoyé, rapporté à ce qu'on a reçu. */
    public double ratio() {
        return recu > 0 ? (double) envoye / recu : 0;
    }

    /**
     * Un fichier du torrent.
     *
     * @param index       sa position dans le torrent (c'est elle qui sert à le désigner au moteur)
     * @param chemin      son chemin à l'intérieur du torrent
     * @param telecharger false si l'utilisateur l'a exclu du téléchargement
     */
    public record Fichier(int index, String chemin, long taille, long recu, boolean telecharger) {

        public double progression() {
            return taille > 0 ? (double) recu / taille : 1;
        }
    }

    /** Un pair connecté : un autre ordinateur avec qui on échange des morceaux. */
    public record Pair(String adresse, String client, double progression, long vitesseDescendante, long vitesseMontante) {
    }
}
